package app.mycar

import android.app.Application
import android.widget.Toast
import app.mycar.core.LongBarLayout
import app.mycar.core.LongBarRegions
import app.mycar.core.SceneOutcome
import app.mycar.core.ShellPort
import app.mycar.core.WheelAction
import app.mycar.platform.ForegroundActivities
import app.mycar.platform.LongBarPreview
import app.mycar.platform.MiddleStrip
import app.mycar.platform.STRIP_MOVE_FAILED
import app.mycar.platform.WheelButtonControls
import app.mycar.platform.install.ApkInstaller
import app.mycar.platform.shell.ShizukuShellPort
import app.mycar.platform.shell.ShizukuStartup
import app.mycar.ui.i18n.tr
import app.mycar.wiring.AndroidAppCatalog
import app.mycar.wiring.AppCloser
import app.mycar.wiring.PrefsSettingsStore
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SaqrApplication : Application() {
    internal val foregroundActivities = ForegroundActivities()
    val apkInstaller by lazy { ApkInstaller(this) }

    val shell: ShellPort get() = shizukuShell

    /** One copy for the app's screens and the overlay launcher, so a pin changed in Settings shows over other apps at once. */
    private val scope = MainScope()
    internal val shizukuStartup by lazy { ShizukuStartup(this) }
    internal lateinit var shizukuShell: ShizukuShellPort
        private set
    internal lateinit var middleStrip: MiddleStrip
        private set
    internal val wheelButtons by lazy { WheelButtonControls(shizukuShell.wheelAvailable) }
    internal val appCloser by lazy { AppCloser(shizukuShell, middleStrip, packageName) }
    internal val longBarPreview by lazy { LongBarPreview(this) }
    val settingsStore by lazy { PrefsSettingsStore(this) }
    val appCatalog by lazy { AndroidAppCatalog(this, scope) }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(foregroundActivities)
        shizukuShell = ShizukuShellPort(this, scope, shizukuStartup)
        val saved = settingsStore.settings.value
        middleStrip = MiddleStrip(this, shizukuShell, scope, LongBarLayout(saved.longBar, saved.longBarZoom), ::showMessage)
        shizukuShell.routeStripGesture = ::routeStripGesture
        scope.launch {
            settingsStore.settings.map { LongBarLayout(it.longBar, it.longBarZoom) }
                .distinctUntilChanged().collect(middleStrip::setLayout)
        }
        scope.launch { shizukuShell.wheelPresses.collect(::handleWheelPress) }
    }

    private suspend fun handleWheelPress(code: Int) {
        if (wheelButtons.learnPress(code)) return
        val action = settingsStore.settings.value.wheelActions[code] ?: return
        action.media?.let {
            shizukuShell.dispatchMedia(it)
            return
        }
        when (action) {
            WheelAction.SHOW_CAR_INFO -> middleStrip.toggleCarInfo()
            WheelAction.SEND_TO_LONG_BAR -> routeStripGesture(LongBarRegions.displayId)
            WheelAction.BRING_BACK_TO_MAIN -> routeStripGesture(0)
            else -> Unit
        }
    }

    private suspend fun routeStripGesture(target: Int): Boolean? {
        val outcome = when {
            target == LongBarRegions.displayId -> middleStrip.sendForeground()
            target == 0 && middleStrip.packageOnStrip.value != null ->
                if (middleStrip.returnForeground()) SceneOutcome.Success else SceneOutcome.Failure(STRIP_MOVE_FAILED)
            else -> return null
        }
        android.util.Log.i("SAQR_GESTURE", "strip route target=$target outcome=$outcome")
        if (outcome is SceneOutcome.Failure) withContext(Dispatchers.Main) {
            showMessage(outcome.reason)
        }
        return outcome is SceneOutcome.Success
    }

    private fun showMessage(reason: String) {
        Toast.makeText(this, tr(reason, settingsStore.settings.value.lang), Toast.LENGTH_SHORT).show()
    }
}
