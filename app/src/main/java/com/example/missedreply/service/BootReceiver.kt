package com.example.missedreply.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.missedreply.core.Perms
import com.example.missedreply.data.Store

/** 부팅 후·앱 업데이트 후 자동 답장이 켜져 있으면 서비스를 다시 시작 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON" -> Unit
            else -> return
        }
        val app = context.applicationContext
        if (Store.get(app).settings.value.masterEnabled && Perms.hasCore(app)) {
            AutoReplyService.start(app)
        }
    }
}
