package com.example.missedreply.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.example.missedreply.core.MissedCallProcessor
import com.example.missedreply.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 전화 상태 변화 수신기(안전망).
 * - 벨이 울릴 때: 어느 SIM 으로 온 전화인지 힌트를 저장
 * - 통화가 끝났을 때: 통화기록에 새 부재중 전화가 있는지 확인
 * 서비스가 시스템에 의해 종료되어 있어도 이 수신기가 깨워 줍니다.
 */
class PhoneStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val app = context.applicationContext
        val store = Store.get(app)
        if (!store.settings.value.masterEnabled) return

        when (intent.getStringExtra(TelephonyManager.EXTRA_STATE)) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                var sub = intent.getIntExtra("subscription", -1)
                if (sub < 0) sub = intent.getIntExtra("android.telephony.extra.SUBSCRIPTION_INDEX", -1)
                var slot = intent.getIntExtra("slot", -1)
                if (slot < 0) slot = intent.getIntExtra("android.telephony.extra.SLOT_INDEX", -1)
                store.saveRingHint(sub, slot, System.currentTimeMillis())
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                // 통화(받은 전화 포함)가 끝난 뒤 감시 서비스가 시스템에 의해 정리됐다면 다시 살림
                AutoReplyService.ensureRunning(app)
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        MissedCallProcessor.processWithRetry(app)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
