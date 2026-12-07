package app.mycar.wiring

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.asImageBitmap
import app.mycar.R
import app.mycar.core.RunningApp
import app.mycar.ui.COULD_NOT_CLOSE
import app.mycar.ui.NEEDS_SHIZUKU_TO_CLOSE
import app.mycar.core.AppComponent
import app.mycar.core.ButtonVisibility
import app.mycar.core.GestureSendTargets
import app.mycar.core.NoShell
import app.mycar.core.SceneOutcome
import app.mycar.core.ScenePort
import app.mycar.core.ScreenId
import app.mycar.core.ScreenSpec
import app.mycar.core.ShellPort
import app.mycar.core.SwipeDirection
import app.mycar.platform.AndroidDisplayPort
import app.mycar.platform.ButtonImage
import app.mycar.platform.HotspotCorner
import app.mycar.platform.MiddleStrip
import app.mycar.platform.NavigationAccessibilityService
import app.mycar.platform.NavigationAction
import app.mycar.platform.OverlayHost
import app.mycar.platform.OverlaySettings
import app.mycar.platform.install.ApkInstallStatus
import app.mycar.platform.install.ApkInstaller
import app.mycar.platform.install.ApkOperation
import app.mycar.platform.shell.GestureMonitorStatus
import app.mycar.ui.components.McIcon
import app.mycar.ui.data.ApkInfo
import app.mycar.ui.data.AppCatalog
import app.mycar.ui.data.ButtonPrefs
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.data.Corner
import app.mycar.ui.data.FloatingButtonPort
import app.mycar.ui.data.InstallState
import app.mycar.ui.data.Installer
import app.mycar.ui.data.NEEDS_SETUP
import app.mycar.ui.data.NEEDS_SHELL
import app.mycar.ui.data.NavAction
import app.mycar.ui.data.SOUND_BLOCKED
import app.mycar.ui.data.ScreenController
import app.mycar.ui.data.Screens
import app.mycar.ui.data.ScreensState
import app.mycar.ui.data.SoundController
import app.mycar.ui.data.SoundState
import app.mycar.ui.data.SpeakerZone
import app.mycar.ui.data.SystemNav
import app.mycar.ui.data.WHEEL_KEY_BLOCKED
import app.mycar.ui.i18n.L10n
import app.mycar.ui.menu.ButtonFace
import app.mycar.ui.i18n.k
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/* The UI ports over the Android platform layer in app.mycar.platform. */

private const val ICON_PX = 144
internal val HELPER_PACKAGES = setOf("app.saqr.bardemo", "app.saqr.probe")
private const val BYTES_PER_MB = 1_048_576L
val NEEDS_OVERLAY_PERMISSION = k("Allow Saqr to draw over other apps, then switch this on again.")
val OVERLAY_FAILED = k("The floating button service could not start.")
internal val MOVE_RUNNING_APP_FAILED = k("Could not move the running app.")

/** Launchable apps read from PackageManager. */
class AndroidAppCatalog(private val context: Context, private val scope: CoroutineScope) : AppCatalog {
    override val apps = MutableStateFlow(emptyList<CarApp>())

    init {
        refresh()
    }

    override fun refresh() {
        scope.launch { apps.value = withContext(Dispatchers.IO) { load() } }
    }

    private fun load(): List<CarApp> {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
            // Saqr itself and its own test helpers are not apps the owner uses.
            .filter { it.activityInfo.packageName != context.packageName && it.activityInfo.packageName !in HELPER_PACKAGES }
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                val activity = info.activityInfo
                val app = activity.applicationInfo
                val name = info.loadLabel(pm).toString().ifBlank { activity.packageName }
                CarApp(
                    component = AppComponent(activity.packageName, activity.name),
                    name = L10n(name),
                    icon = McIcon.GRID,
                    color = 0xFF5B6575,
                    image = circularIcon(info.loadIcon(pm), ICON_PX).asImageBitmap(),
                    version = runCatching { pm.getPackageInfo(activity.packageName, 0).versionName }.getOrNull().orEmpty(),
                    sizeMb = (java.io.File(app.sourceDir).length() / BYTES_PER_MB).toInt(),
                    system = app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                )
            }
            .sortedBy { it.name.en.lowercase() }
    }
}

/** The UI's installer port over the platform [ApkInstaller]. States map one to one. */
class AndroidInstaller(private val installer: ApkInstaller, scope: CoroutineScope) : Installer {
    override val state = MutableStateFlow<InstallState>(InstallState.Idle)

    init {
        scope.launch { installer.status.collect { state.value = it.toState() } }
    }

    private fun ApkInstallStatus.toState(): InstallState = when (this) {
        ApkInstallStatus.Idle -> InstallState.Idle
        is ApkInstallStatus.Progress -> InstallState.Progress(bytes, totalBytes)
        is ApkInstallStatus.WaitingForUpload -> InstallState.WaitingForUpload(url)
        is ApkInstallStatus.Ready -> InstallState.Ready(ApkInfo(apk.packageName, apk.fileName, apk.byteCount, apk.sha256))
        is ApkInstallStatus.Applying -> InstallState.Applying(operation == ApkOperation.UNINSTALL)
        is ApkInstallStatus.UserActionRequired -> InstallState.NeedsUser(intent, retryAfterAction)
        is ApkInstallStatus.Success -> InstallState.Success(packageName, operation == ApkOperation.UNINSTALL)
        is ApkInstallStatus.Failure -> InstallState.Failure(reason)
    }

    override fun documentPickerIntent(): Intent = installer.documentPickerIntent()
    override suspend fun prepareFromUri(uri: Uri): Boolean = installer.prepareFromUri(uri)
    override suspend fun download(url: String): Boolean = installer.download(url)
    override suspend fun receiveFromPhone(): Boolean = installer.receiveFromPhone()
    override suspend fun installPrepared(): Boolean = installer.installPrepared()
    override suspend fun uninstall(packageName: String): Boolean = installer.uninstall(packageName)

    override fun discard() {
        installer.discardPrepared()
    }
}

/** A display as the UI names it. Unknown displays keep the name Android gives them. */
internal fun carScreen(context: Context, spec: ScreenSpec): CarScreen {
    val label = when (spec.id) {
        Screens.MAIN -> k("Main")
        Screens.DRIVER_STRIP -> k("Driver strip")
        Screens.REAR -> k("Rear")
        Screens.ROOF -> k("Roof")
        else -> spec.name
    }
    val mode = context.getSystemService(DisplayManager::class.java)?.getDisplay(spec.id.value)?.mode
    val size = mode?.let { "${it.physicalWidth}x${it.physicalHeight}" }.orEmpty()
    return CarScreen(spec.id, label, size, viewOnly = spec.id == Screens.DRIVER_STRIP)
}

/** Screens from DisplayManager; launches and mirroring through [AndroidDisplayPort]. */
internal class AndroidScreenController(
    private val context: Context,
    private val port: AndroidDisplayPort,
    private val apps: () -> List<CarApp>,
    private val shell: ShellPort = NoShell,
    private val moveRunningApp: (String, Int) -> Boolean = { _, _ -> false },
    private val middleStrip: MiddleStrip,
    private val closer: AppCloser,
) : ScreenController, ScenePort, AutoCloseable {
    override suspend fun runningApps(): List<RunningApp>? = closer.running()

    override suspend fun closeApp(packageName: String): String? {
        if (!closer.connected) return NEEDS_SHIZUKU_TO_CLOSE
        if (!closer.close(packageName)) return COULD_NOT_CLOSE
        state.update { it.copy(appOn = it.appOn.filterValues { id -> id != packageName }) }
        return null
    }

    override val canBringToMain: Boolean get() = shell.connected

    /** A live move when the helper is there and the app is running; a fresh start on that screen otherwise. */
    override suspend fun sendApp(appId: String, to: ScreenId): String? {
        val app = apps().firstOrNull { it.id == appId } ?: return k("This app is no longer installed.")
        if (to == Screens.DRIVER_STRIP) return (middleStrip.sendApp(app.component) as? SceneOutcome.Failure)?.reason
        if (shell.connected && moveRunningApp(app.component.packageName, to.value)) {
            state.update { it.moved(app.component.packageName, to) }
            return null
        }
        return (launch(app.component, to) as? SceneOutcome.Failure)?.reason
    }

    override fun bringToMain(appId: String): String? {
        val app = apps().firstOrNull { it.id == appId } ?: return k("This app is no longer installed.")
        if (!shell.connected) return NEEDS_SHELL
        if (!moveRunningApp(app.component.packageName, Screens.MAIN.value)) return MOVE_RUNNING_APP_FAILED
        state.update { it.moved(app.component.packageName, Screens.MAIN) }
        return null
    }

    override val state = MutableStateFlow(ScreensState(emptyList()))
    private var pendingMirror: ScreenId? = null
    private var reported = emptySet<Int>()
    private val subscription = port.observeScreens { specs ->
        val screens = specs.filter { it.id !in Screens.NOT_FITTED }.map { carScreen(context, it) }
        state.update { it.copy(screens = screens) }
    }

    override fun launch(app: AppComponent, screen: ScreenId): SceneOutcome {
        val outcome = port.launch(app, screen)
        if (outcome is SceneOutcome.Success) state.update { it.moved(app.packageName, screen) }
        return outcome
    }

    override fun mirror(from: ScreenId, to: ScreenId, on: Boolean): SceneOutcome {
        val outcome = port.mirror(from, to, on)
        if (outcome is SceneOutcome.Success) state.update { it.copy(mirrored = if (on) it.mirrored + to else it.mirrored - to) }
        return outcome
    }

    override fun setAudio(screen: ScreenId, zone: Int): SceneOutcome = port.setAudio(screen, zone)

    /**
     * What the accessibility service saw in front on the other displays. It corrects Saqr's own launch
     * records for those displays; a display it has not reported on keeps the record.
     */
    fun onWindows(seen: Map<Int, String>) = state.update { now ->
        val tracked = now.screens.map { it.id.value }.toSet() - Screens.DRIVER_STRIP.value
        val stripPackage = now.appOn[Screens.DRIVER_STRIP]
        val physical = seen.filter { it.key in tracked && it.value != stripPackage }
        val others = now.appOn.filterKeys {
            it == Screens.MAIN || it == Screens.DRIVER_STRIP || it.value !in reported
        } + physical.mapKeys { ScreenId(it.key) }
        reported = reported + physical.keys
        now.copy(appOn = others)
    }

    fun onStrip(packageName: String?) = state.update {
        if (packageName != null) it.moved(packageName, Screens.DRIVER_STRIP)
        else it.copy(appOn = it.appOn - Screens.DRIVER_STRIP)
    }

    override fun moveApp(appId: String, to: ScreenId): String? {
        val app = apps().firstOrNull { it.id == appId } ?: return k("This app is no longer installed.")
        return (launch(app.component, to) as? SceneOutcome.Failure)?.reason
    }

    /** Turning mirroring on first asks for the system screen-sharing consent; the switch flips when it is granted. */
    override fun setMirror(screen: ScreenId, on: Boolean): String? {
        if (!on) return (mirror(Screens.MAIN, screen, false) as? SceneOutcome.Failure)?.reason
        val outcome = port.requestMirrorConsent(screen)
        if (outcome is SceneOutcome.Failure) return outcome.reason
        pendingMirror = screen
        return null
    }

    /** The accessibility service knows which app is in front; it relaunches that app on the target display. */
    override suspend fun sendForegroundApp(to: ScreenId): String? {
        if (to == Screens.DRIVER_STRIP) return (middleStrip.sendForeground() as? SceneOutcome.Failure)?.reason
        val targets = GestureSendTargets()
        val direction = SwipeDirection.entries.firstOrNull { targets.screenFor(it) == to } ?: return k("This screen cannot receive apps.")
        return (NavigationAccessibilityService.sendForegroundApp(context, direction, targets) as? SceneOutcome.Failure)?.reason
    }

    fun onMirrorConsent(outcome: SceneOutcome) {
        val target = pendingMirror
        pendingMirror = null
        if (target != null && outcome is SceneOutcome.Success) state.update { it.copy(mirrored = it.mirrored + target) }
    }

    override fun close() = subscription.close()
}

/** The car runs audio in legacy mode with no zones, so sound routing is shown disabled. */
class BlockedSoundController : SoundController {
    override val state = MutableStateFlow(SoundState(SOUND_BLOCKED, emptyMap(), emptyMap()))
    override fun setZone(screen: ScreenId, zone: SpeakerZone) = Unit
    override fun setVolume(screen: ScreenId, volume: Int) = Unit
}

private const val POLL_MS = 2000L

class AccessibilitySystemNav(
    private val context: Context,
    scope: CoroutineScope,
    gestureStatus: StateFlow<GestureMonitorStatus>,
) : SystemNav {
    override val accessibilityEnabled = MutableStateFlow(NavigationAccessibilityService.isConnected)
    override val gestureNote = MutableStateFlow<String?>(null)
    override val recentPackages = NavigationAccessibilityService.recentPackages

    init {
        // The platform layer says why the two-finger send gesture is off, in its own words.
        scope.launch {
            combine(NavigationAccessibilityService.gestureStatus, gestureStatus) { accessibility, monitor ->
                when (monitor) {
                    GestureMonitorStatus.SUPPORTED -> null
                    GestureMonitorStatus.UNSUPPORTED -> context.getString(R.string.gesture_unsupported)
                    else -> context.getString(accessibility.messageRes)
                }
            }.collect { gestureNote.value = it }
        }
        // The service exposes no callback, so its state is polled while Saqr is open.
        scope.launch {
            while (true) {
                delay(POLL_MS)
                refresh()
            }
        }
    }

    override fun refresh() {
        accessibilityEnabled.value = NavigationAccessibilityService.isConnected
    }

    override fun perform(action: NavAction): String? {
        if (!NavigationAccessibilityService.isConnected) return NEEDS_SETUP
        val platform = if (action == NavAction.BACK) NavigationAction.BACK else NavigationAction.HOME
        return (NavigationAccessibilityService.perform(context, platform) as? SceneOutcome.Failure)?.reason
    }

    override fun openSetup(): String? = (NavigationAccessibilityService.openSetup(context) as? SceneOutcome.Failure)?.reason
}

/** Floating button state over the overlay windows: visibility and corner live in [OverlaySettings]. */
class OverlayFloatingButton(private val context: Context, scope: CoroutineScope, nav: SystemNav) : FloatingButtonPort, AutoCloseable {
    private val overlay = OverlaySettings(context)
    private val prefs = uiPrefs(context)
    override val state = MutableStateFlow(read())
    private val subscription = overlay.observeVisibility { visibility -> state.update { it.copy(hidden = visibility == ButtonVisibility.HIDDEN) } }

    init {
        // Wheel keys reach apps through the accessibility service only.
        scope.launch {
            nav.accessibilityEnabled.collect { on -> state.update { it.copy(wheelKeyBlockedReason = if (on) null else WHEEL_KEY_BLOCKED) } }
        }
    }

    private fun read(): ButtonPrefs = loadButtonPrefs(prefs).copy(
        hidden = overlay.visibility == ButtonVisibility.HIDDEN,
        corner = Corner.valueOf(overlay.hotspotCorner.name),
        overApps = OverlayHost.isEnabled(context),
        face = overlay.buttonFace,
        // Kept with the overlay's own settings: the button is drawn by a service that outlives this screen.
        idleFadeSeconds = overlay.idleFadeSeconds,
        idleOpacity = overlay.idleOpacity,
    )

    override val image = MutableStateFlow(if (overlay.buttonImageStamp != 0L) ButtonImage.load(context) else null)

    override suspend fun setImage(uri: Uri?): String? {
        if (uri == null) {
            ButtonImage.clear(context)
        } else if (!withContext(Dispatchers.IO) { ButtonImage.save(context, uri) }) {
            return IMAGE_UNREADABLE
        }
        image.value = if (uri == null) null else ButtonImage.load(context)
        if (uri != null) update { it.copy(face = ButtonFace.PHOTO) }
        // The stamp tells the overlay window, which runs outside this screen, to load the new picture.
        overlay.buttonImageStamp = if (uri == null) 0L else System.currentTimeMillis()
        return null
    }

    override fun hide() = overlay.setVisibility(ButtonVisibility.HIDDEN)
    override fun show() = overlay.setVisibility(ButtonVisibility.SHOWN)

    override fun update(transform: (ButtonPrefs) -> ButtonPrefs) {
        state.update(transform)
        val now = state.value
        saveButtonPrefs(prefs, now)
        overlay.hotspotCorner = HotspotCorner.valueOf(now.corner.name)
        overlay.buttonFace = now.face
        overlay.idleFadeSeconds = now.idleFadeSeconds
        overlay.idleOpacity = now.idleOpacity
    }

    override fun setOverApps(on: Boolean): String? {
        if (on && !Settings.canDrawOverlays(context)) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return NEEDS_OVERLAY_PERMISSION
        }
        if (!OverlayHost.setEnabled(context, on)) return OVERLAY_FAILED
        state.update { it.copy(overApps = on) }
        return null
    }

    override fun close() = subscription.close()
}

val IMAGE_UNREADABLE = k("Could not read that image.")
