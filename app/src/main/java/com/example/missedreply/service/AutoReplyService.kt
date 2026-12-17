package com.example.missedreply.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.CallLog
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.missedreply.MainActivity
import com.example.missedreply.R
import com.example.missedreply.core.MissedCallProcessor
import com.example.missedreply.core.Perms
import com.example.missedreply.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 항상 켜져 있는 포그라운드 서비스.
 * 통화기록이 바뀔 때마다 새 부재중 전화가 있는지 확인해 자동 답장을 보냅니다.
 */
class AutoReplyService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var observer: ContentObserver? = null
    private var debounceJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        registerCallLogObserver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val n = buildNotification()
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, n)
            }
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed", e)
            running = false
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        Store.get(applicationContext).serviceAliveAt = System.currentTimeMillis()
        // 시작 시점에 한 번 확인(서비스가 꺼져 있던 사이 생긴 전화 등)
        scope.launch { MissedCallProcessor.process(applicationContext) }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        observer?.let { contentResolver.unregisterContentObserver(it) }
        observer = null
        scope.cancel()
        super.onDestroy()
    }

    private fun registerCallLogObserver() {
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                debounceJob?.cancel()
                debounceJob = scope.launch {
                    delay(1500)
                    MissedCallProcessor.process(applicationContext)
                }
            }
        }
        try {
            contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, obs)
            observer = obs
        } catch (e: Exception) {
            Log.e(TAG, "registerContentObserver failed", e)
        }
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(CHANNEL_ID, "자동 답장 동작 상태", NotificationManager.IMPORTANCE_LOW)
            ch.description = "부재중 알리미가 백그라운드에서 동작 중임을 표시합니다."
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reply)
            .setContentTitle("부재중 알리미 사용 중")
            .setContentText("부재중 전화가 오면 설정한 문자를 자동으로 보냅니다.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }

    companion object {
        private const val TAG = "AutoReplyService"
        private const val CHANNEL_ID = "service_status"
        private const val NOTIFICATION_ID = 1001

        /** 이 프로세스에서 서비스가 포그라운드로 동작 중인지 */
        @Volatile
        var running: Boolean = false
            private set

        /**
         * 자동 답장이 켜져 있고 권한이 있는데 서비스가 꺼져 있으면 다시 시작합니다.
         * 통화가 끝난 직후·부팅 후·화면 복귀 시 호출해 "통화 후 기능이 꺼지는" 상황을 막습니다.
         * (Android 12+ 백그라운드 시작 제한에 걸리면 조용히 실패하며, 그때도
         *  PhoneStateReceiver 가 부재중 처리는 계속 수행합니다.)
         */
        fun ensureRunning(ctx: Context) {
            val app = ctx.applicationContext
            if (running) return
            if (!Store.get(app).settings.value.masterEnabled) return
            if (!Perms.hasCore(app)) return
            start(app)
        }

        fun start(ctx: Context) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, AutoReplyService::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "start failed", e)
            }
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, AutoReplyService::class.java))
        }
    }
}
