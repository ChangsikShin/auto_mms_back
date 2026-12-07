package com.example.missedreply.core

import android.content.Context
import android.provider.CallLog
import android.util.Log
import com.example.missedreply.data.AppSettings
import com.example.missedreply.data.HistoryEntry
import com.example.missedreply.data.NumberUtil
import com.example.missedreply.data.Schedule
import com.example.missedreply.data.Status
import com.example.missedreply.data.Store
import com.example.missedreply.data.TargetFilter
import com.example.missedreply.data.TemplateRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 통화기록에서 새 부재중 전화를 찾아 규칙에 맞으면 자동 답장을 보냅니다.
 * 서비스(통화기록 감시)와 PHONE_STATE 수신기가 둘 다 호출해도 중복 발송되지 않도록
 * Mutex + "마지막으로 처리한 통화기록 ID" 로 막습니다.
 */
object MissedCallProcessor {

    private const val TAG = "MissedCallProcessor"

    /** 이보다 오래된 부재중 전화에는 답장하지 않음(앱이 꺼져 있던 동안의 전화 등) */
    private const val MAX_AGE_MS = 15 * 60 * 1000L

    private val mutex = Mutex()

    /** 통화 종료 직후에는 통화기록 기록이 조금 늦을 수 있어 몇 번 나눠 확인 */
    suspend fun processWithRetry(ctx: Context) {
        delay(2000)
        process(ctx)
        delay(3000)
        process(ctx)
    }

    suspend fun process(ctx: Context) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    processLocked(ctx.applicationContext)
                } catch (e: Exception) {
                    Log.e(TAG, "process failed", e)
                }
            }
        }
    }

    private fun processLocked(app: Context) {
        val store = Store.get(app)
        val settings = store.settings.value
        if (!settings.masterEnabled) return
        if (!Perms.hasCore(app)) return

        val last = store.lastCallLogId
        if (last < 0) {
            // 처음 켠 순간을 기준점으로 삼아, 과거 부재중 전화에는 답장하지 않음
            val max = CallLogReader.maxId(app)
            if (max >= 0) store.lastCallLogId = max
            return
        }

        val rows = CallLogReader.readNewer(app, last)
        if (rows.isEmpty()) return

        val sims = SimHelper.activeSims(app)
        val now = System.currentTimeMillis()
        var maxSeen = last
        for (row in rows) {
            maxSeen = maxOf(maxSeen, row.id)
            val missed = row.type == CallLog.Calls.MISSED_TYPE ||
                (settings.includeRejected && row.type == CallLog.Calls.REJECTED_TYPE)
            if (!missed) continue
            if (now - row.date > MAX_AGE_MS) continue
            try {
                handleMissed(app, store, settings, sims, row, now)
            } catch (e: Exception) {
                Log.e(TAG, "handleMissed failed", e)
            }
        }
        store.lastCallLogId = maxSeen
    }

    private fun handleMissed(
        app: Context,
        store: Store,
        s: AppSettings,
        sims: List<SimInfo>,
        row: CallRow,
        now: Long
    ) {
        val sim = SimHelper.resolveForCall(app, row, sims, store)
        if (sim == null) {
            skip(store, row, -1, "어느 SIM으로 온 전화인지 알 수 없어 보내지 않았어요")
            return
        }

        val rule = s.ruleFor(sim.slotIndex)
        if (!rule.enabled) return // 사용자가 이 번호의 자동 답장을 꺼 둔 경우: 조용히 무시

        if (NumberUtil.isHidden(row.number)) {
            skip(store, row, sim.slotIndex, "발신번호 표시 제한 전화")
            return
        }
        val norm = NumberUtil.normalize(row.number)
        if (!NumberUtil.canReceiveText(norm, s.mobileOnly)) {
            skip(store, row, sim.slotIndex, "문자를 받을 수 없는 번호(일반전화·대표번호 등)")
            return
        }
        if (!Schedule.isActive(rule, row.date)) {
            skip(store, row, sim.slotIndex, "설정한 답장 시간 밖")
            return
        }
        when (s.targetFilter) {
            TargetFilter.SAVED_ONLY -> if (row.name == null) {
                skip(store, row, sim.slotIndex, "연락처에 저장되지 않은 번호(저장된 번호에만 답장 설정)")
                return
            }
            TargetFilter.UNSAVED_ONLY -> if (row.name != null) {
                skip(store, row, sim.slotIndex, "연락처에 저장된 번호(모르는 번호에만 답장 설정)")
                return
            }
            TargetFilter.ALL -> Unit
        }
        if (s.cooldownMinutes > 0) {
            val sinceLast = now - store.lastSentAt(norm)
            if (sinceLast < s.cooldownMinutes * 60_000L) {
                skip(store, row, sim.slotIndex, "${s.cooldownMinutes}분 안에 이미 답장한 번호")
                return
            }
        }

        val tpl = store.templates.value.firstOrNull { it.id == rule.templateId }
        if (tpl == null) {
            skip(store, row, sim.slotIndex, "선택된 답장 문구가 없음")
            return
        }
        val body = TemplateRenderer.render(tpl.body, row.name, norm, row.date)
        if (body.isBlank()) {
            skip(store, row, sim.slotIndex, "문구가 비어 있음")
            return
        }

        val id = store.newHistoryId()
        store.addHistory(
            HistoryEntry(
                id = id,
                time = now,
                number = norm,
                name = row.name,
                slotIndex = sim.slotIndex,
                status = Status.SENDING,
                detail = "전송 중",
                preview = body
            )
        )
        store.markSent(norm, now)
        MessageSender.send(
            app,
            SendRequest(
                historyId = id,
                subId = sim.subId,
                to = NumberUtil.dialable(row.number),
                body = body,
                imagePath = tpl.imagePath,
                mode = s.sendMode,
                fallbackToSms = s.mmsFallback
            )
        )
    }

    private fun skip(store: Store, row: CallRow, slot: Int, reason: String) {
        val hidden = NumberUtil.isHidden(row.number)
        store.addHistory(
            HistoryEntry(
                id = store.newHistoryId(),
                time = System.currentTimeMillis(),
                number = if (hidden) "" else NumberUtil.normalize(row.number),
                name = row.name,
                slotIndex = slot,
                status = Status.SKIPPED,
                detail = reason,
                preview = ""
            )
        )
    }

    /**
     * 테스트 발송: 지정한 번호로 선택한 SIM·문구를 실제로 보내 봅니다.
     * @return 실패 사유(문제 없으면 null)
     */
    fun sendTest(ctx: Context, to: String, slotIndex: Int, templateId: String?): String? {
        val app = ctx.applicationContext
        val store = Store.get(app)
        val s = store.settings.value
        if (!Perms.hasCore(app)) return "먼저 권한을 허용해 주세요"
        val sim = SimHelper.activeSims(app).firstOrNull { it.slotIndex == slotIndex }
            ?: return "선택한 SIM을 찾을 수 없어요"
        val tpl = store.templates.value.firstOrNull { it.id == templateId } ?: return "문구를 선택해 주세요"
        val dest = NumberUtil.dialable(to)
        if (dest.count { it.isDigit() } < 8) return "받는 번호를 확인해 주세요"

        val now = System.currentTimeMillis()
        val body = TemplateRenderer.render(tpl.body, "홍길동", NumberUtil.normalize(dest), now)
        if (body.isBlank()) return "문구가 비어 있어요"

        val id = store.newHistoryId()
        store.addHistory(
            HistoryEntry(
                id = id,
                time = now,
                number = NumberUtil.normalize(dest),
                name = null,
                slotIndex = slotIndex,
                status = Status.SENDING,
                detail = "테스트 발송 · 전송 중",
                preview = body
            )
        )
        MessageSender.send(
            app,
            SendRequest(
                historyId = id,
                subId = sim.subId,
                to = dest,
                body = body,
                imagePath = tpl.imagePath,
                mode = s.sendMode,
                fallbackToSms = s.mmsFallback
            )
        )
        return null
    }
}
