package app.mycar.platform.shell

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import app.mycar.MainActivity
import app.mycar.R
import app.mycar.SaqrApplication
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

/** Holds the process alive for the bounded startup attempt even when Saqr is closed. */
class ShizukuStartService : Service() {
    private val scope = MainScope()
    private var attempt: Job? = null
    private var latestStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        if (attempt?.isActive == true) return START_NOT_STICKY
        val startup = (application as SaqrApplication).shizukuStartup
        try {
            startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        } catch (_: RuntimeException) {
            startup.serviceUnavailable()
            stopSelf(startId)
            return START_NOT_STICKY
        }
        attempt = scope.launch {
            try {
                startup.run()
            } finally {
                stopSelf(latestStartId)
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) {
        (application as SaqrApplication).shizukuStartup.serviceUnavailable()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        val title = getText(R.string.shizuku_starting)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, title, NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, NOTIFICATION_ID, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(title)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    internal companion object {
        private const val CHANNEL = "shizuku_startup"
        private const val NOTIFICATION_ID = 1103

        fun request(context: Context) {
            if (Shizuku.pingBinder()) return
            try {
                context.startForegroundService(Intent(context, ShizukuStartService::class.java))
            } catch (_: RuntimeException) {
                (context.applicationContext as SaqrApplication).shizukuStartup.serviceUnavailable()
            }
        }
    }
}
