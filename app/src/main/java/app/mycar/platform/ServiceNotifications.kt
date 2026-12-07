package app.mycar.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.view.Display
import android.view.View
import android.view.WindowManager
import app.mycar.MainActivity

internal fun Context.overlayContext(display: Display): Context =
    createDisplayContext(display).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)

internal fun WindowManager.removeOverlayView(view: View) {
    try {
        removeViewImmediate(view)
    } catch (_: IllegalArgumentException) {
        // The window manager may already have removed a window on a disconnected display.
    }
}

internal fun Service.foregroundNotification(
    id: Int,
    channel: String,
    title: Int,
    icon: Int,
    actionLabel: Int,
    actionIntent: Intent,
): Notification {
    val manager = checkNotNull(getSystemService(NotificationManager::class.java))
    manager.createNotificationChannel(NotificationChannel(channel, getText(title), NotificationManager.IMPORTANCE_LOW))
    val open = PendingIntent.getActivity(this, id, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val action = PendingIntent.getService(this, id, actionIntent, PendingIntent.FLAG_IMMUTABLE)
    return Notification.Builder(this, channel)
        .setSmallIcon(icon)
        .setContentTitle(getText(title))
        .setContentIntent(open)
        .setOngoing(true)
        .addAction(Notification.Action.Builder(Icon.createWithResource(this, icon), getText(actionLabel), action).build())
        .build()
}
