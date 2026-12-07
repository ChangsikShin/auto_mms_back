package com.example.missedreply.core

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import kotlin.math.abs

data class SimInfo(
    /** 0 = SIM 1, 1 = SIM 2 */
    val slotIndex: Int,
    val subId: Int,
    val carrier: String,
    /** 이 SIM 의 전화번호(통신사가 SIM 에 기록해 둔 경우에만 표시됨) */
    val number: String?
)

/** 듀얼 SIM 관련 도우미 */
object SimHelper {

    @SuppressLint("MissingPermission")
    fun activeSims(ctx: Context): List<SimInfo> {
        if (!Perms.granted(ctx, android.Manifest.permission.READ_PHONE_STATE)) return emptyList()
        val sm = ctx.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
        val list: List<SubscriptionInfo> = try {
            sm.activeSubscriptionInfoList ?: emptyList()
        } catch (e: SecurityException) {
            emptyList()
        }
        return list.sortedBy { it.simSlotIndex }.map { info ->
            SimInfo(
                slotIndex = info.simSlotIndex,
                subId = info.subscriptionId,
                carrier = info.carrierName?.toString().orEmpty(),
                number = phoneNumber(ctx, sm, info)
            )
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun phoneNumber(ctx: Context, sm: SubscriptionManager, info: SubscriptionInfo): String? {
        val n: String? = try {
            if (Build.VERSION.SDK_INT >= 33) {
                if (Perms.granted(ctx, android.Manifest.permission.READ_PHONE_NUMBERS)) {
                    sm.getPhoneNumber(info.subscriptionId)
                } else {
                    null
                }
            } else {
                info.number
            }
        } catch (e: Exception) {
            null
        }
        return n?.takeIf { it.isNotBlank() }
    }

    /** 통화기록의 계정 정보(PhoneAccount)로 구독(subId)을 찾습니다. */
    @SuppressLint("MissingPermission")
    private fun subIdForAccount(ctx: Context, accountId: String?, component: String?): Int? {
        if (accountId.isNullOrBlank()) return null
        val telecom = ctx.getSystemService(TelecomManager::class.java) ?: return null
        val tm = ctx.getSystemService(TelephonyManager::class.java) ?: return null
        val handles = try {
            telecom.callCapablePhoneAccounts
        } catch (e: SecurityException) {
            return null
        }
        val match = handles.firstOrNull {
            it.id == accountId &&
                (component.isNullOrBlank() || it.componentName.flattenToString() == component)
        } ?: return null
        val subId = try {
            tm.createForPhoneAccountHandle(match)?.subscriptionId
        } catch (e: Exception) {
            null
        }
        return subId?.takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID }
    }

    /**
     * 부재중 전화가 어느 SIM 으로 왔는지 판별합니다. 확신할 수 없으면 null.
     * 1) 통화기록의 계정 → 구독 매핑
     * 2) 계정 ID 자체가 구독 ID 인 경우
     * 3) 활성 SIM 이 1개뿐인 경우
     * 4) 벨이 울릴 때 저장해 둔 SIM 힌트
     */
    fun resolveForCall(ctx: Context, row: CallRow, sims: List<SimInfo>, store: com.example.missedreply.data.Store): SimInfo? {
        if (sims.isEmpty()) return null

        subIdForAccount(ctx, row.accountId, row.accountComponent)?.let { sid ->
            sims.firstOrNull { it.subId == sid }?.let { return it }
        }
        row.accountId?.toIntOrNull()?.let { sid ->
            sims.firstOrNull { it.subId == sid }?.let { return it }
        }
        if (sims.size == 1) return sims[0]

        val hintAt = store.ringHintAt()
        if (hintAt > 0 && abs(row.date - hintAt) < 120_000L) {
            val hs = store.ringHintSubId()
            if (hs >= 0) sims.firstOrNull { it.subId == hs }?.let { return it }
            val slot = store.ringHintSlot()
            if (slot >= 0) sims.firstOrNull { it.slotIndex == slot }?.let { return it }
        }
        return null
    }
}
