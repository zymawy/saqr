package app.mycar.wiring

import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.core.content.edit
import app.mycar.SaqrApplication
import app.mycar.core.PinnedApps
import app.mycar.core.SceneOutcome
import app.mycar.platform.AndroidDisplayPort
import app.mycar.platform.NavigationAccessibilityService
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.PortSceneController
import app.mycar.ui.data.currentSteps
import app.mycar.ui.data.defaultPins
import app.mycar.ui.data.kidsScene
import app.mycar.ui.data.userApps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The app's real dependencies: displays, overlay, accessibility service and database from the
 * platform layer. Fakes remain only where the car shares no data (battery, temperatures, tires),
 * and those show "not shared" instead of made-up numbers.
 */
class RealDeps(activity: ComponentActivity) : AutoCloseable {
    val displayPort: AndroidDisplayPort = AndroidDisplayPort(activity, onMirrorConsentResult = { outcome -> onMirrorConsent(outcome) })
    private val scope = activity.lifecycleScope
    private val prefs = uiPrefs(activity)
    private val saqr = activity.application as SaqrApplication
    private val apps = saqr.appCatalog
    private val screens = AndroidScreenController(
        activity, displayPort, { apps.apps.value }, saqr.shell, saqr.shizukuShell::moveRunningApp, saqr.middleStrip, saqr.appCloser,
    )
    private val sound = BlockedSoundController()
    private val nav = AccessibilitySystemNav(activity, scope, saqr.shizukuShell.gestureStatus)
    private val button = OverlayFloatingButton(activity, scope, nav)
    private val car = RoomCarData(activity, scope)
    private val settings = saqr.settingsStore
    private val scenes = PortSceneController(
        screens,
        current = { currentSteps(screens.state.value, sound.state.value, apps.apps.value) },
        initial = loadScenes(prefs),
        onChange = { saveScenes(prefs, it) },
    )

    val deps = AppDeps(
        apps = apps,
        installer = AndroidInstaller(saqr.apkInstaller, scope),
        screens = screens,
        sound = sound,
        scenes = scenes,
        car = car,
        settings = settings,
        button = button,
        systemNav = nav,
        shizuku = saqr.shizukuShell,
        previewLongBar = saqr.longBarPreview::show,
        media = saqr.shizukuShell,
        wheelButtons = saqr.wheelButtons,
    )

    init {
        scope.launch { NavigationAccessibilityService.appsOnOtherDisplays.collect(screens::onWindows) }
        scope.launch { saqr.middleStrip.packageOnStrip.collect(screens::onStrip) }
        // First run: the app list arrives off the main thread, so the defaults wait for it. Done once, then the user owns both.
        scope.launch {
            val installed = apps.apps.first { it.isNotEmpty() }
            if (prefs.getBoolean(KEY_SEEDED, false)) return@launch
            if (settings.settings.value.pins.ordered.isEmpty()) settings.update { it.copy(pins = PinnedApps(defaultPins(installed))) }
            if (scenes.scenes.value.isEmpty()) kidsScene(installed)?.let(scenes::add)
            if (userApps(installed).isNotEmpty()) prefs.edit { putBoolean(KEY_SEEDED, true) }
        }
    }

    private fun onMirrorConsent(outcome: SceneOutcome) {
        screens.onMirrorConsent(outcome)
    }

    /** Re-reads what may have changed while another app or a system screen was in front. */
    fun onResume() {
        saqr.shizukuShell.refresh()
        apps.refresh()
        nav.refresh()
        car.reload()
    }

    override fun close() {
        screens.close()
        button.close()
    }
}

private const val KEY_SEEDED = "defaults_seeded"
