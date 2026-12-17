package com.example.missedreply.service

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.missedreply.core.MessageSender
import com.example.missedreply.core.SendRequest
import com.example.missedreply.data.SendMode
import com.example.missedreply.data.Status
import com.example.missedreply.data.Store

/** SMS/MMS 발송 결과를 받아 기록을 갱신합니다. MMS 실패 시 SMS 로 대체 전송합니다. */
class SendResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MessageSender.ACTION_SENT) return
        val app = context.applicationContext
        val store = Store.get(app)

        val id = intent.getLongExtra("id", 0L)
        val kind = intent.getStringExtra("kind") ?: "sms"
        val code = resultCode

        if (code == Activity.RESULT_OK) {
            store.updateHistory(id) {
                if (it.status == Status.SENDING) {
                    it.copy(status = Status.SENT, detail = if (kind == "mms") "MMS 발송 완료" else "문자 발송 완료")
                } else {
                    it
                }
            }
            if (kind == "mms") MessageSender.cleanup(app, id)
            return
        }

        if (kind == "mms") MessageSender.cleanup(app, id)

        val reason = MessageSender.errorText(kind, code)
        if (kind == "mms" && intent.getBooleanExtra("fallback", false)) {
            val req = SendRequest(
                historyId = id,
                subId = intent.getIntExtra("subId", -1),
                to = intent.getStringExtra("to").orEmpty(),
                body = intent.getStringExtra("body").orEmpty(),
                imagePath = null,
                mode = SendMode.SMS,
                fallbackToSms = false
            )
            store.updateHistory(id) { it.copy(detail = "MMS 실패($reason) → 문자로 재전송 중") }
            MessageSender.sendSms(app, req)
            return
        }

        store.updateHistory(id) { it.copy(status = Status.FAILED, detail = "발송 실패: $reason") }
        store.history.value.firstOrNull { it.id == id }?.number?.takeIf { it.isNotBlank() }?.let { store.clearSent(it) }
    }
}
