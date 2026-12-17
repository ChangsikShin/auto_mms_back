package com.example.missedreply.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.FileProvider
import com.example.missedreply.data.SendMode
import com.example.missedreply.data.Status
import com.example.missedreply.data.Store
import com.example.missedreply.service.SendResultReceiver
import java.io.File

data class SendRequest(
    val historyId: Long,
    val subId: Int,
    val to: String,
    val body: String,
    val imagePath: String?,
    val mode: SendMode,
    /** MMS 실패 시 문자(SMS)로 다시 보낼지 */
    val fallbackToSms: Boolean
)

/** SMS(장문 자동 분할) / MMS 발송. 항상 지정한 SIM(subId)으로 보냅니다. */
object MessageSender {

    private const val TAG = "MessageSender"
    const val ACTION_SENT = "com.example.missedreply.SENT"

    fun send(ctx: Context, req: SendRequest) {
        val app = ctx.applicationContext
        val store = Store.get(app)

        if (req.mode == SendMode.MMS) {
            try {
                sendMms(app, req)
                return
            } catch (e: Exception) {
                Log.w(TAG, "MMS start failed", e)
                if (!req.fallbackToSms) {
                    store.updateHistory(req.historyId) {
                        it.copy(status = Status.FAILED, detail = "MMS 전송 시작 실패: ${e.message ?: e.javaClass.simpleName}")
                    }
                    return
                }
                store.updateHistory(req.historyId) { it.copy(detail = "MMS 시작 실패 → 문자로 전송 중") }
            }
        }
        sendSms(app, req)
    }

    /** SMS 만 사용 (MMS 실패 후 재전송 용도) */
    fun sendSms(ctx: Context, req: SendRequest) {
        val app = ctx.applicationContext
        try {
            val sm = smsManager(app, req.subId)
            val pi = resultIntent(app, req, "sms")
            val parts = sm.divideMessage(req.body)
            if (parts.size <= 1) {
                sm.sendTextMessage(req.to, null, req.body, pi, null)
            } else {
                val sentIntents = ArrayList<PendingIntent>()
                repeat(parts.size) { sentIntents.add(pi) }
                sm.sendMultipartTextMessage(req.to, null, parts, sentIntents, null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "SMS send failed", e)
            val store = Store.get(app)
            store.updateHistory(req.historyId) {
                it.copy(status = Status.FAILED, detail = "문자 발송 실패: ${e.message ?: e.javaClass.simpleName}")
            }
            store.history.value.firstOrNull { it.id == req.historyId }?.number
                ?.takeIf { it.isNotBlank() }?.let { store.clearSent(it) }
        }
    }

    private fun sendMms(ctx: Context, req: SendRequest) {
        val image = req.imagePath?.let { File(it) }?.takeIf { it.exists() }?.readBytes()
        val pdu = MmsPduBuilder.buildSendReq(to = req.to, text = req.body, image = image)

        val dir = File(ctx.cacheDir, "mms").apply { mkdirs() }
        val file = File(dir, "send_${req.historyId}.pdu")
        file.writeBytes(pdu)

        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        // 시스템의 MMS 서비스(com.android.phone)가 PDU 파일을 읽을 수 있게 허용
        try {
            ctx.grantUriPermission("com.android.phone", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            Log.w(TAG, "grantUriPermission failed", e)
        }
        smsManager(ctx, req.subId).sendMultimediaMessage(ctx, uri, null, null, resultIntent(ctx, req, "mms"))
    }

    fun cleanup(ctx: Context, historyId: Long) {
        runCatching { File(File(ctx.cacheDir, "mms"), "send_$historyId.pdu").delete() }
    }

    private fun smsManager(ctx: Context, subId: Int): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) {
            ctx.getSystemService(SmsManager::class.java).createForSubscriptionId(subId)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getSmsManagerForSubscriptionId(subId)
        }

    private fun resultIntent(ctx: Context, req: SendRequest, kind: String): PendingIntent {
        val intent = Intent(ctx, SendResultReceiver::class.java)
            .setAction(ACTION_SENT)
            .putExtra("id", req.historyId)
            .putExtra("kind", kind)
            .putExtra("to", req.to)
            .putExtra("body", req.body)
            .putExtra("subId", req.subId)
            .putExtra("fallback", kind == "mms" && req.fallbackToSms)
        val requestCode = (req.historyId and 0x3FFFFFFFL).toInt() * 2 + if (kind == "mms") 1 else 0
        return PendingIntent.getBroadcast(
            ctx,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun errorText(kind: String, code: Int): String {
        if (kind == "mms") {
            return when (code) {
                2 -> "MMS APN 설정 오류"
                3 -> "MMS 서버에 연결하지 못함(모바일 데이터 확인)"
                4 -> "MMS 서버 응답 오류"
                5 -> "MMS 입출력 오류"
                7 -> "MMS 설정 오류"
                8 -> "데이터 네트워크 없음"
                else -> "MMS 오류($code)"
            }
        }
        return when (code) {
            1 -> "일반 오류"
            2 -> "무선 꺼짐(비행기 모드)"
            3 -> "PDU 오류"
            4 -> "통신 불가 지역"
            5 -> "발송 한도 초과"
            7, 8 -> "발송이 허용되지 않는 번호"
            else -> "오류($code)"
        }
    }
}
