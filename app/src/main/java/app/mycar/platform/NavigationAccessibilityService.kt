package app.mycar.platform

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.StringRes
import app.mycar.R
import app.mycar.core.GestureSendTargets
import app.mycar.core.SceneOutcome
import app.mycar.core.SwipeDirection
import app.mycar.ui.menu.GlassBackdrop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NavigationAction { BACK, HOME }

enum class GestureSendStatus(@get:StringRes val messageRes: Int) {
    ACCESSIBILITY_DISABLED(R.string.navigation_enable_setup),
    UNSUPPORTED(R.string.gesture_unsupported),
}

class NavigationAccessibilityService : AccessibilityService() {
    private val foreground by lazy { ForegroundWindowTracker(packageName) }
    private val gestureLauncher by lazy { GestureSendLauncher(this) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = this
        // The public SDK provides consuming motion subscriptions only. Leave them unset.
        mutableGestureStatus.value = GestureSendStatus.UNSUPPORTED
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            foreground.windowChanged(event.displayId, event.packageName?.toString(), event.className?.toString())
            mutableRecentPackages.value = foreground.recent
            mutableOtherDisplays.value = foreground.onOtherDisplays
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 && !event.isPrintingKey) {
            Log.d("SAQR_KEYS", "keyCode=${event.keyCode} scanCode=${event.scanCode} action=${event.action}")
        }
        return false
    }

    override fun onInterrupt() = foreground.clear()

    override fun onUnbind(intent: Intent): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        foreground.clear()
        if (connected === this) {
            connected = null
            mutableGestureStatus.value = GestureSendStatus.ACCESSIBILITY_DISABLED
        }
    }

    companion object {
        @Volatile
        private var connected: NavigationAccessibilityService? = null
        private val mutableGestureStatus = MutableStateFlow(GestureSendStatus.ACCESSIBILITY_DISABLED)

        val gestureStatus: StateFlow<GestureSendStatus> = mutableGestureStatus.asStateFlow()
        private val mutableRecentPackages = MutableStateFlow(emptyList<String>())

        /** Apps recently in front on the main display, newest first. Empty until the service has seen some. */
        val recentPackages: StateFlow<List<String>> = mutableRecentPackages.asStateFlow()
        private val mutableOtherDisplays = MutableStateFlow(emptyMap<Int, String>())

        /** The app last seen in front on each display other than the main one, by display id. */
        val appsOnOtherDisplays: StateFlow<Map<Int, String>> = mutableOtherDisplays.asStateFlow()

        val isConnected: Boolean get() = connected != null

        /** A blurred picture of the main display for the launcher's glass buttons, or null when it cannot be had. */
        internal suspend fun glassBackdrop(): GlassBackdrop? = ScreenGrab.backdrop(connected)

        /** The app in front on the main display, as far as the service has seen. Null for the car's home, Saqr, or unknown. */
        val foregroundPackage: String? get() = connected?.foreground?.current?.packageName

        /** Sends from an explicit user control, independently of touchscreen observation. */
        fun sendForegroundApp(
            context: Context,
            direction: SwipeDirection,
            targets: GestureSendTargets = GestureSendTargets(),
        ): SceneOutcome {
            val service = connected ?: return SceneOutcome.Failure(context.getString(R.string.navigation_enable_setup))
            return service.gestureLauncher.send(service.foreground.current, direction, targets)
        }

        fun perform(context: Context, action: NavigationAction): SceneOutcome {
            val service = connected ?: return SceneOutcome.Failure(context.getString(R.string.navigation_enable_setup))
            val globalAction = when (action) {
                NavigationAction.BACK -> GLOBAL_ACTION_BACK
                NavigationAction.HOME -> GLOBAL_ACTION_HOME
            }
            return if (service.performGlobalAction(globalAction)) {
                SceneOutcome.Success
            } else {
                SceneOutcome.Failure(context.getString(R.string.navigation_action_unavailable))
            }
        }

        /** Opens the system page so the user can decide whether to enable Saqr. */
        fun openSetup(context: Context): SceneOutcome = try {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            SceneOutcome.Success
        } catch (_: RuntimeException) {
            SceneOutcome.Failure(context.getString(R.string.navigation_setup_unavailable))
        }
    }
}
