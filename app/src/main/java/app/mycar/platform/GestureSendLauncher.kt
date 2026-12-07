package app.mycar.platform

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.Display
import app.mycar.R
import app.mycar.core.AppComponent
import app.mycar.core.GestureSendTargets
import app.mycar.core.SceneOutcome
import app.mycar.core.SwipeDirection

internal data class ForegroundWindow(val packageName: String, val className: String?)

internal class ForegroundWindowTracker(private val ownPackage: String) {
    @Volatile
    var current: ForegroundWindow? = null
        private set

    /** Packages that were in front on the main display, newest first, each once. Kept in memory only. */
    @Volatile
    var recent: List<String> = emptyList()
        private set

    /** The app last seen in front on each other display, by display id. A system window there clears it. */
    @Volatile
    var onOtherDisplays: Map<Int, String> = emptyMap()
        private set

    private fun isApp(packageName: String?): Boolean = !packageName.isNullOrBlank() && packageName != ownPackage &&
        packageName != "com.android.systemui" && packageName != "com.autolink" && !packageName.startsWith("com.autolink.")

    fun windowChanged(displayId: Int, packageName: String?, className: String?) {
        if (displayId < 0) return
        val app = packageName?.takeIf(::isApp)
        if (displayId != Display.DEFAULT_DISPLAY) {
            onOtherDisplays = if (app != null) onOtherDisplays + (displayId to app) else onOtherDisplays - displayId
            return
        }
        if (app != null) recent = (listOf(app) + recent.filterNot { it == app }).take(RECENT_LIMIT)
        current = app?.let { ForegroundWindow(it, className) }
    }

    fun clear() {
        current = null
    }

    private companion object {
        const val RECENT_LIMIT = 12
    }
}

internal class GestureSendLauncher(private val context: Context) {
    fun send(window: ForegroundWindow?, direction: SwipeDirection, targets: GestureSendTargets): SceneOutcome {
        return try {
            val launcher = window?.let(::findLauncher)
                ?: return SceneOutcome.Failure(context.getString(R.string.gesture_no_foreground_app))
            AndroidDisplayPort.launch(context, launcher, targets.screenFor(direction))
        } catch (_: PackageManager.NameNotFoundException) {
            SceneOutcome.Failure(context.getString(R.string.gesture_no_foreground_app))
        } catch (_: RuntimeException) {
            SceneOutcome.Failure(context.getString(R.string.gesture_no_foreground_app))
        }
    }

    private fun findLauncher(window: ForegroundWindow): AppComponent? {
        val packages = context.packageManager
        val packageName = window.packageName
        val appFlags = packages.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0)).flags
        if (appFlags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) return null

        val flags = PackageManager.ResolveInfoFlags.of(0)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(packageName)
        if (packages.queryIntentActivities(home, flags).isNotEmpty()) return null

        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
        val activities = packages.queryIntentActivities(launcher, flags).map { it.activityInfo }
            .filter { it.packageName == packageName && it.exported && it.enabled }
        val activity = activities.firstOrNull { it.name == window.className } ?: activities.firstOrNull() ?: return null
        return AppComponent(activity.packageName, activity.name)
    }
}
