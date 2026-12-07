package app.mycar.platform

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Display
import app.mycar.R
import app.mycar.SaqrApplication
import app.mycar.core.ButtonVisibility
import app.mycar.wiring.OverlayButton
import app.mycar.wiring.OverlayPanel

class OverlayHost : Service() {
    private val settings by lazy { OverlaySettings(this) }
    private val foregroundActivities get() = (application as SaqrApplication).foregroundActivities
    private var windowContext: Context? = null
    private var subscription: AutoCloseable? = null
    private var foregroundSubscription: AutoCloseable? = null
    private var button: OverlayButtonWindow? = null
    private var hotspot: CornerHotspot? = null

    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startHost(startId)
            ACTION_SHOW_BUTTON, ACTION_HIDE_BUTTON -> {
                if (windowContext == null) {
                    stopSelf(startId)
                } else {
                    val visibility = if (intent.action == ACTION_SHOW_BUTTON) ButtonVisibility.SHOWN else ButtonVisibility.HIDDEN
                    settings.setVisibility(visibility)
                }
            }
            else -> stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun startHost(startId: Int) {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf(startId)
            return
        }
        if (windowContext != null) return

        try {
            startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            val displays = checkNotNull(getSystemService(DisplayManager::class.java))
            val display = checkNotNull(displays.getDisplay(Display.DEFAULT_DISPLAY))
            windowContext = overlayContext(display)
            foregroundSubscription = foregroundActivities.observe(::render)
            subscription = settings.observeWindowSettings(::render)
        } catch (exception: RuntimeException) {
            Log.w(TAG, "Could not start the floating button", exception)
            stopSelf(startId)
        }
    }

    private fun render() {
        val context = windowContext ?: return
        val visibility = settings.visibility
        try {
            // The launcher stays up over Saqr's own screens too: it is the only floating button there is.
            // Both launcher windows are added once and stay; hiding only makes the button's window see-through.
            val launcher = button ?: OverlayButtonWindow(
                context, settings,
                button = { window -> OverlayButton(window, application as SaqrApplication) },
                panel = { window -> OverlayPanel(window, application as SaqrApplication) },
            ).also { button = it }
            launcher.refresh()
            launcher.saqrInFront = foregroundActivities.isForegroundOn(Display.DEFAULT_DISPLAY)
            if (visibility == ButtonVisibility.HIDDEN) {
                val corner = settings.hotspotCorner
                val timeout = settings.doubleTapTimeoutMs
                if (hotspot?.corner != corner || hotspot?.timeoutMs != timeout) {
                    closeHotspot()
                    hotspot = CornerHotspot(context, corner, timeout) { settings.setVisibility(ButtonVisibility.SHOWN) }
                }
            } else {
                closeHotspot()
            }
            getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification())
        } catch (exception: RuntimeException) {
            Log.w(TAG, "Could not update the floating button", exception)
            stopSelf()
        }
    }

    private fun notification(): Notification {
        // The action is always Show: the notification is the way back that cannot be lost, and hiding
        // is only ever done from a sheet that asks first.
        return foregroundNotification(
            NOTIFICATION_ID, CHANNEL, R.string.overlay_notification, android.R.drawable.ic_menu_view, R.string.overlay_show_button,
            Intent(this, OverlayHost::class.java).setAction(ACTION_SHOW_BUTTON),
        )
    }

    private fun closeButton() {
        val window = button
        button = null
        window?.close()
    }

    private fun closeHotspot() {
        val window = hotspot
        hotspot = null
        window?.close()
    }

    override fun onDestroy() {
        subscription?.close()
        subscription = null
        foregroundSubscription?.close()
        foregroundSubscription = null
        windowContext = null
        closeButton()
        closeHotspot()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SaqrOverlay"
        private const val CHANNEL = "floating_button"
        private const val NOTIFICATION_ID = 1102
        private const val ACTION_START = "app.mycar.overlay.START"
        private const val ACTION_SHOW_BUTTON = "app.mycar.overlay.SHOW_BUTTON"
        private const val ACTION_HIDE_BUTTON = "app.mycar.overlay.HIDE_BUTTON"

        fun isEnabled(context: Context): Boolean = OverlaySettings(context).enabled

        fun setEnabled(context: Context, enabled: Boolean): Boolean {
            OverlaySettings(context).enabled = enabled
            if (enabled) return start(context)
            context.stopService(Intent(context, OverlayHost::class.java))
            return true
        }

        fun show(context: Context): Boolean {
            OverlaySettings(context).setVisibility(ButtonVisibility.SHOWN)
            return start(context)
        }

        fun hide(context: Context) = OverlaySettings(context).setVisibility(ButtonVisibility.HIDDEN)

        internal fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            return try {
                context.startForegroundService(Intent(context, OverlayHost::class.java).setAction(ACTION_START))
                true
            } catch (exception: RuntimeException) {
                Log.w(TAG, "Could not start the floating button service", exception)
                false
            }
        }
    }
}
