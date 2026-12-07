package app.mycar.wiring

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.mycar.MainActivity
import app.mycar.R
import app.mycar.SaqrApplication
import app.mycar.core.DisplayRegistry
import app.mycar.core.GestureSendTargets
import app.mycar.core.LongBarRegions
import app.mycar.core.SceneOutcome
import app.mycar.core.ScreenId
import app.mycar.core.SwipeDirection
import app.mycar.platform.AndroidDisplayPort
import app.mycar.platform.GestureSendStatus
import app.mycar.platform.NavigationAccessibilityService
import app.mycar.platform.NavigationAction
import app.mycar.platform.OverlaySettings
import app.mycar.platform.OverlayWindowScope
import app.mycar.platform.shell.GestureMonitorStatus
import app.mycar.ui.ElsewhereSheet
import app.mycar.ui.HideButtonSheet
import app.mycar.ui.SendSheet
import app.mycar.ui.movedMessage
import app.mycar.ui.components.Ic
import app.mycar.ui.components.MEDIA_FAILED
import app.mycar.ui.components.MEDIA_NEEDS_SHIZUKU
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.icon
import app.mycar.ui.components.label
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.data.Corner
import app.mycar.ui.data.NEEDS_SHELL
import app.mycar.ui.data.Screens
import app.mycar.ui.data.ScreensState
import app.mycar.ui.data.Settings
import app.mycar.ui.data.launcherRow
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.menu.ButtonFace
import app.mycar.ui.menu.ClusterApp
import app.mycar.ui.menu.ClusterButton
import app.mycar.ui.menu.ClusterItem
import app.mycar.ui.menu.ClusterKey
import app.mycar.ui.menu.ClusterLayout
import app.mycar.ui.menu.GlassBackdrop
import app.mycar.ui.menu.IdleFade
import app.mycar.ui.menu.ClusterMenu
import app.mycar.ui.menu.MenuColors
import app.mycar.ui.menu.OverlayGeometry
import app.mycar.ui.theme.McTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val BRIGHTNESS_PENDING = k("Brightness needs the on-car test first")
/** How dark the screen gets behind the open cluster when the user asks for dimming. */
private const val DIM = 0.2f
private val CANNOT_RECEIVE = k("This screen cannot receive apps.")

/** What the send sheet is about to move: one chosen app, or whatever is in front on the main screen. */
private sealed interface SendTarget {
    data object Foreground : SendTarget
    data class App(val app: CarApp) : SendTarget
}

internal fun screensNow(context: Context): List<CarScreen> {
    val displays = context.getSystemService(DisplayManager::class.java)?.displays.orEmpty()
        .filterNot { it.name == LongBarRegions.virtualDisplayName }
    return DisplayRegistry().resolveAll(displays.map { ScreenId(it.displayId) }).filter { it.id !in Screens.NOT_FITTED }.map { carScreen(context, it) }
}

/** Opens Saqr: on its all-apps grid when [grid] is set, on the mirror choice when [mirror] is. */
private fun openSaqr(context: Context, grid: Boolean = false, mirror: Boolean = false) {
    val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra(MainActivity.EXTRA_OPEN_GRID, grid).putExtra(MainActivity.EXTRA_OPEN_MIRROR, mirror)
    runCatching { context.startActivity(intent) }
}

/** The collapsed button's picture: the user's own photo, or the Saqr mark. */
@Composable
internal fun ButtonFaceView(face: ButtonFace, photo: ImageBitmap?) {
    when {
        face == ButtonFace.PHOTO && photo != null -> Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else -> Box(Modifier.fillMaxSize().background(MenuColors.owner), contentAlignment = Alignment.Center) {
            Ic(McIcon.FALCON, (ClusterLayout.CENTER_SIZE * 0.62f).dp, tint = Color.White)
        }
    }
}

/** Theme, canvas scale and language for anything drawn in the overlay windows. */
@Composable
private fun LauncherTheme(window: OverlayWindowScope, settings: Settings, content: @Composable () -> Unit) {
    McTheme(settings.dark, Color(settings.accent), rtl = settings.lang == Lang.AR) {
        CompositionLocalProvider(LocalDensity provides Density(window.scale, 1f), LocalLang provides settings.lang, content = content)
    }
}

/** The round button, alone in its own small window over the car's home and every app. */
@Composable
internal fun OverlayButton(window: OverlayWindowScope, app: SaqrApplication) {
    val settings by app.settingsStore.settings.collectAsState()
    SideEffect { window.setSide(settings.menuSide) }
    // Faint after a wait without a touch; solid at once on a touch or while the cluster is open.
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(window.lastTouchMs, window.open, window.idleFadeMs) {
        val fade = IdleFade(window.idleFadeMs, window.lastTouchMs, window.open)
        idle = false
        val wait = fade.waitFrom(SystemClock.uptimeMillis()) ?: return@LaunchedEffect
        delay(wait)
        idle = true
    }
    LauncherTheme(window, settings) {
        ClusterButton(
            t("Saqr menu"), (idle || window.faded) && !window.open,
            onClick = { if (window.faded && !window.open) window.wake() else window.showCluster(!window.open) },
            idleAlpha = window.idleAlpha,
        ) { ButtonFaceView(window.face, window.image) }
    }
}

/**
 * The cluster around the button, drawn in the full-screen window that is always there. It reads the
 * settings and pins the app saves.
 */
@Composable
internal fun OverlayPanel(window: OverlayWindowScope, app: SaqrApplication) {
    val context = window.context
    val settings by app.settingsStore.settings.collectAsState()
    val apps by app.appCatalog.apps.collectAsState()
    val recents by NavigationAccessibilityService.recentPackages.collectAsState()
    val gesture by NavigationAccessibilityService.gestureStatus.collectAsState()
    val shellGesture by app.shizukuShell.gestureStatus.collectAsState()
    val mediaConnected by app.shizukuShell.mediaConnected.collectAsState()
    val stripApp by app.middleStrip.packageOnStrip.collectAsState()
    val showCarInfo by app.middleStrip.showingCarInfo.collectAsState()
    val scope = rememberCoroutineScope()
    val lang = settings.lang
    val open = window.open
    var sending by remember { mutableStateOf<SendTarget?>(null) }
    // An app the user tapped that is already showing on another display, and that display.
    var away by remember { mutableStateOf<Pair<CarApp, CarScreen>?>(null) }

    // One picture of the screen per opening, taken as the cluster starts to open and dropped when it closes.
    var backdrop by remember { mutableStateOf<GlassBackdrop?>(null) }
    LaunchedEffect(open) { backdrop = if (open) NavigationAccessibilityService.glassBackdrop() else null }

    // Hiding always asks first, in a sheet that says how to bring the button back.
    var confirmHide by remember { mutableStateOf(false) }
    var showRunning by remember { mutableStateOf(false) }
    val overlay = remember { OverlaySettings(context) }

    LaunchedEffect(sending, away, confirmHide, showRunning) { window.holdPanel(sending != null || away != null || confirmHide || showRunning) }
    // Installs and removals made while Saqr was closed show up the next time the cluster opens.
    LaunchedEffect(open) { if (open) app.appCatalog.refresh() }

    fun say(text: String) = Toast.makeText(context, tr(text, lang), Toast.LENGTH_SHORT).show()
    fun report(outcome: SceneOutcome) {
        if (outcome is SceneOutcome.Failure) say(outcome.reason)
    }

    LauncherTheme(window, settings) {
        run {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val setupNote = if (gesture == GestureSendStatus.ACCESSIBILITY_DISABLED) t("enable in setup") else null
                val row = launcherRow(settings.pins.ordered, recents, apps)
                val ring = buildList {
                    add(ClusterItem(ClusterKey.BACK, t("Back"), McIcon.BACK, flipInRtl = true, note = setupNote))
                    add(ClusterItem(ClusterKey.HOME, t("Home"), McIcon.HOME, note = setupNote))
                    add(ClusterItem(ClusterKey.CLOSE, t("Close app"), McIcon.CLOSE, note = setupNote))
                    add(ClusterItem(ClusterKey.SEND, t("Send to screen"), McIcon.SEND))
                    add(ClusterItem(ClusterKey.TRAY, t("All apps"), McIcon.DOWNLOAD))
                    add(ClusterItem(ClusterKey.MIRROR, t("Mirror"), McIcon.MIRROR))
                    if (stripApp != null) {
                        val label = if (showCarInfo) t("Show app strip") else t("Show car info")
                        add(ClusterItem(ClusterKey.CAR_INFO, label, McIcon.GAUGE))
                    }
                    add(ClusterItem(ClusterKey.HIDE, t("Hide button"), McIcon.HIDE))
                    add(ClusterItem(ClusterKey.BRIGHTNESS, t("Brightness"), McIcon.SUN, note = t("not available")))
                    ClusterKey.entries.forEach { key ->
                        val action = key.mediaAction ?: return@forEach
                        val note = if (mediaConnected) null else t(MEDIA_NEEDS_SHIZUKU)
                        add(ClusterItem(key, t(action.label), action.icon, note = note))
                    }
                    // Pointless while Saqr itself is in front.
                    if (!window.saqrInFront) add(ClusterItem(ClusterKey.OWNER, t("Open Saqr"), McIcon.FALCON))
                }
                ClusterMenu(
                    open = open,
                    onToggle = { window.showCluster(false) },
                    centerX = OverlayGeometry.centerX(settings.menuSide, maxWidth.value),
                    centerY = window.centerY,
                    side = settings.menuSide,
                    ring = ring,
                    apps = row.map { ClusterApp(it.id, it.name.get(lang), it.icon, Color(it.color), it.image) },
                    centerLabel = t("Saqr menu"),
                    dim = if (settings.dimBehindMenu) DIM else 0f,
                    backdrop = backdrop,
                    centerFace = null,
                    onAppLongPress = { id ->
                        window.showCluster(false)
                        sending = row.firstOrNull { it.id == id }?.let(SendTarget::App)
                    },
                    onApp = { id ->
                        window.showCluster(false)
                        row.firstOrNull { it.id == id }?.let { tapped ->
                            // Starting it again would not bring it over when it is already running on another display.
                            val display = if (stripApp == tapped.component.packageName) LongBarRegions.displayId
                            else NavigationAccessibilityService.appsOnOtherDisplays.value.entries.firstOrNull { it.value == tapped.component.packageName }?.key
                            val screen = display?.let { d -> screensNow(context).firstOrNull { it.id.value == d } }
                            if (screen != null) away = tapped to screen else report(AndroidDisplayPort.launch(context, tapped.component, Screens.MAIN))
                        }
                    },
                    onItemLongPress = { key ->
                        // Holding Close app or All apps lists everything that is running.
                        if (key == ClusterKey.CLOSE || key == ClusterKey.TRAY) {
                            window.showCluster(false)
                            showRunning = true
                        }
                    },
                    onItem = { key ->
                        val mediaAction = key.mediaAction
                        if (mediaAction == null) window.showCluster(false)
                        when (key) {
                            ClusterKey.BACK -> report(NavigationAccessibilityService.perform(context, NavigationAction.BACK))
                            ClusterKey.HOME -> report(NavigationAccessibilityService.perform(context, NavigationAction.HOME))
                            ClusterKey.CLOSE -> scope.launch { closeForegroundApp(app, context, lang, ::say) }
                            ClusterKey.SEND -> sending = SendTarget.Foreground
                            ClusterKey.HIDE -> confirmHide = true
                            ClusterKey.TRAY -> openSaqr(context, grid = true)
                            // Screen sharing can only be granted from an activity, so the choice of screen is made in Saqr.
                            ClusterKey.MIRROR -> openSaqr(context, mirror = true)
                            ClusterKey.CAR_INFO -> app.middleStrip.toggleCarInfo()
                            ClusterKey.BRIGHTNESS -> say(BRIGHTNESS_PENDING)
                            ClusterKey.OWNER -> openSaqr(context)
                            ClusterKey.MEDIA_PREVIOUS, ClusterKey.MEDIA_PLAY_PAUSE, ClusterKey.MEDIA_NEXT -> scope.launch {
                                if (!mediaConnected) say(MEDIA_NEEDS_SHIZUKU)
                                else if (!app.shizukuShell.dispatchMedia(checkNotNull(mediaAction))) say(MEDIA_FAILED)
                            }
                        }
                    },
                )
                if (showRunning) OverlayRunningSheet(app, context, lang, ::say) { showRunning = false }
                if (confirmHide) {
                    val corner = Corner.valueOf(overlay.hotspotCorner.name).label
                    HideButtonSheet(corner, onClose = { confirmHide = false }) {
                        confirmHide = false
                        window.hide()
                    }
                }
                away?.let { (there, screen) ->
                    val pkg = there.component.packageName
                    ElsewhereSheet(
                        there, screen, app.shell.connected, onClose = { away = null },
                        onOpenThere = {
                            away = null
                            if (screen.id == Screens.DRIVER_STRIP) scope.launch {
                                report(app.middleStrip.sendApp(there.component))
                            } else report(AndroidDisplayPort.launch(context, there.component, screen.id))
                        },
                        onBringHere = {
                            away = null
                            scope.launch {
                                if (!app.shell.connected) {
                                    say(NEEDS_SHELL)
                                } else if (!withContext(Dispatchers.IO) { app.shizukuShell.moveRunningApp(pkg, Screens.MAIN.value) }) {
                                    say(MOVE_RUNNING_APP_FAILED)
                                }
                            }
                        },
                    )
                }
                val target = sending
                if (target != null) {
                    val chosen = (target as? SendTarget.App)?.app
                    val swipeNote = when (shellGesture) {
                        GestureMonitorStatus.SUPPORTED -> null
                        GestureMonitorStatus.UNSUPPORTED -> R.string.gesture_unsupported
                        else -> gesture.messageRes
                    }
                    SendSheet(
                        chosen, swipeNote?.takeIf { chosen == null }?.let { tr(context.getString(it), lang) },
                        remember(target) { ScreensState(screensNow(context)) },
                        onClose = { sending = null },
                        onMover = {
                            sending = null
                            openSaqr(context)
                        },
                    ) { screen ->
                        sending = null
                        scope.launch {
                            // The chosen app, or the one in front on Main: moved as it is where the shell helper allows.
                            val pkg = chosen?.component?.packageName ?: NavigationAccessibilityService.foregroundPackage
                            val name = chosen?.name?.get(lang) ?: apps.firstOrNull { it.component.packageName == pkg }?.name?.get(lang)
                            if (screen.id == Screens.DRIVER_STRIP) {
                                val outcome = if (chosen == null) app.middleStrip.sendForeground()
                                else app.middleStrip.sendApp(chosen.component)
                                if (outcome is SceneOutcome.Failure) say(outcome.reason)
                                else say(movedMessage(name ?: tr("App", lang), screen, live = true, lang))
                                return@launch
                            }
                            val live = pkg != null && app.shell.connected && withContext(Dispatchers.IO) { app.shizukuShell.moveRunningApp(pkg, screen.id.value) }
                            when {
                                live -> say(movedMessage(name ?: pkg.orEmpty(), screen, live = true, lang))
                                chosen != null -> {
                                    // Not running, or no helper: start it on that screen.
                                    val outcome = AndroidDisplayPort.launch(context, chosen.component, screen.id)
                                    if (outcome is SceneOutcome.Failure) say(outcome.reason) else say(movedMessage(name.orEmpty(), screen, app.shell.connected, lang))
                                }
                                else -> {
                                    val targets = GestureSendTargets()
                                    val direction = SwipeDirection.entries.firstOrNull { targets.screenFor(it) == screen.id }
                                    val outcome = if (direction == null) SceneOutcome.Failure(CANNOT_RECEIVE) else NavigationAccessibilityService.sendForegroundApp(context, direction, targets)
                                    if (outcome is SceneOutcome.Failure) say(outcome.reason) else say(movedMessage(name ?: tr("App", lang), screen, live = false, lang))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
