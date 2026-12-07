package app.mycar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.mycar.ui.components.LocalToast
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.data.Screens
import app.mycar.ui.data.Settings
import app.mycar.ui.format.Fmt
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.tr
import app.mycar.ui.menu.ClusterLayout
import app.mycar.ui.menu.MenuSide
import app.mycar.ui.screens.AppGrid
import app.mycar.ui.screens.AppManagerScreen
import app.mycar.ui.screens.AppStandIn
import app.mycar.ui.screens.HomeBackground
import app.mycar.ui.screens.HomeScreen
import app.mycar.ui.screens.MoverScreen
import app.mycar.ui.screens.SettingsScreen
import app.mycar.ui.screens.SoundScreen
import app.mycar.ui.screens.dash.DashScreen
import app.mycar.ui.screens.player.PlayerScreen
import app.mycar.ui.theme.DesignCanvas
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TOAST_MS = 2600L

/** Space the page keeps clear on the launcher side, so the floating button over Saqr never covers content. */
private val DOCK = (ClusterLayout.CENTER_INSET + ClusterLayout.CENTER_SIZE / 2 + 16f).dp
private val PAGE_PAD = 56.dp

/** The whole UI over [AppDeps]: the real ones from the wiring package, or the fakes in tests. */
@Composable
fun SaqrApp(deps: AppDeps, nav: Nav = remember { Nav() }) {
    val settings by deps.settings.settings.collectAsState()
    val fmt = remember(settings.units, settings.lang) { Fmt(settings.units, settings.lang) }
    var toast by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val showToast = remember { { message: String -> toast = ((toast?.first ?: 0) + 1) to message } }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(TOAST_MS)
            toast = null
        }
    }
    McTheme(settings.dark, Color(settings.accent), rtl = settings.lang == Lang.AR) {
        DesignCanvas {
            CompositionLocalProvider(LocalLang provides settings.lang, LocalFmt provides fmt, LocalToast provides showToast) {
                Box(Modifier.fillMaxSize()) {
                    Shell(deps, settings, nav)
                    ToastHost(toast?.second)
                }
            }
        }
    }
}

@Composable
private fun Shell(deps: AppDeps, settings: Settings, nav: Nav) {
    val lang = LocalLang.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val apps by deps.apps.apps.collectAsState()
    val screens by deps.screens.state.collectAsState()
    val gestureNote by deps.systemNav.gestureNote.collectAsState()
    val frontApp = apps.firstOrNull { it.id == screens.appOn[Screens.MAIN] && it.installed }

    BackHandler(nav.canGoBack) { nav.back() }

    Box(Modifier.fillMaxSize().background(Mc.colors.bg)) {
        // Moves talk to the shell helper, which is slow, so they run off the main thread and report when done.
        val send: (CarApp, CarScreen) -> Unit = { app, to ->
            scope.launch {
                val live = deps.screens.canBringToMain
                val failure = withContext(Dispatchers.IO) { deps.screens.sendApp(app.id, to.id) }
                toast(failure?.let { tr(it, lang) } ?: movedMessage(app.name.get(lang), to, live, lang))
            }
        }
        // Drawn under the car's status and bottom bars too; the content below stays clear of them.
        if (nav.route == Route.HOME) HomeBackground(settings, Modifier.fillMaxSize())
        val left = settings.menuSide == MenuSide.LEFT
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
                .absolutePadding(if (left) DOCK else PAGE_PAD, 24.dp, if (left) PAGE_PAD else DOCK, 24.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            if (nav.route != Route.APP) PageHeader(settings.appName.get(lang), nav.route, nav::go)
            when (nav.route) {
                Route.HOME -> HomeScreen(deps, settings, nav, apps, screens, onSend = send) { openOnMain(deps, nav, it, lang, toast) }
                Route.MOVER -> MoverScreen(deps, apps, screens, onSend = send)
                Route.SOUND -> SoundScreen(deps, apps, screens)
                Route.APPS -> AppManagerScreen(deps, apps, onOpen = { openOnMain(deps, nav, it, lang, toast) }, onMove = { nav.openSend(it.id) })
                Route.DASH -> DashScreen(deps, settings, nav)
                Route.SETTINGS -> SettingsScreen(deps, settings, apps, onHideButton = { nav.hideAsk = true })
                Route.PLAYER -> PlayerScreen()
                Route.APP -> AppStandIn(apps.firstOrNull { it.id == nav.openApp }, onBack = { nav.back() }, onHome = nav::home)
            }
        }

        AppGrid(nav.gridOpen, apps, settings.appName.get(lang), onClose = { nav.gridOpen = false }, onTool = nav::go) { app ->
            openOnMain(deps, nav, app, lang, toast)
        }
        val pickTarget = screens.screens.firstOrNull { it.id == nav.pickFor }
        if (pickTarget != null) {
            val recent by deps.systemNav.recentPackages.collectAsState()
            AppPickerSheet(
                pickTarget, movableApps(pickTarget, screens, settings.pins.ordered, recent, apps), deps.screens.canBringToMain,
                onClose = { nav.pickFor = null },
            ) { app ->
                nav.pickFor = null
                send(app, pickTarget)
            }
        }
        if (nav.runningOpen) RunningAppsHost(deps, apps) { nav.runningOpen = false }
        if (nav.hideAsk) {
            val button by deps.button.state.collectAsState()
            HideButtonSheet(button.corner.label, onClose = { nav.hideAsk = false }) {
                nav.hideAsk = false
                deps.button.hide()
            }
        }
        if (nav.mirrorOpen) {
            MirrorSheet(screens, onClose = nav::closeMirror) { screen, on ->
                val failure = deps.screens.setMirror(screen.id, on)
                toast(
                    failure?.let { tr(it, lang) }
                        ?: if (on) "${tr("Mirroring Main to", lang)} ${tr(screen.label, lang)}" else "${tr("Mirror off", lang)}: ${tr(screen.label, lang)}",
                )
            }
        }
        val away = apps.firstOrNull { it.id == nav.elsewhereApp }
        val awayOn = away?.let { screens.elsewhere(it.id) }
        if (away != null && awayOn != null) {
            ElsewhereSheet(
                away, awayOn, deps.screens.canBringToMain, onClose = { nav.elsewhereApp = null },
                onOpenThere = {
                    nav.elsewhereApp = null
                    if (awayOn.id == Screens.DRIVER_STRIP) send(away, awayOn)
                    else deps.screens.moveApp(away.id, awayOn.id)?.let { toast(tr(it, lang)) }
                },
                onBringHere = {
                    nav.elsewhereApp = null
                    scope.launch {
                        val failure = withContext(Dispatchers.IO) { deps.screens.bringToMain(away.id) }
                        if (failure != null) toast(tr(failure, lang)) else nav.openApp(away.id)
                    }
                },
            )
        }
        if (nav.sheetOpen) {
            // A chosen app is launched on the picked screen; without one, whatever is in front on Main is moved.
            val chosen = apps.firstOrNull { it.id == nav.sendApp && it.installed }
            SendSheet(chosen ?: frontApp, gestureNote.takeIf { chosen == null }, screens, onClose = { nav.sheetOpen = false }, onMover = { nav.go(Route.MOVER) }) { screen ->
                nav.sheetOpen = false
                if (chosen != null) {
                    send(chosen, screen)
                } else {
                    scope.launch {
                        val failure = deps.screens.sendForegroundApp(screen.id)
                        toast(failure?.let { tr(it, lang) } ?: "${tr("Sent to", lang)} ${tr(screen.label, lang)}")
                    }
                }
            }
        }
    }
}

/** Launches [app] on the main screen and shows its stand-in page, or reports why the car refused. */
private fun openOnMain(deps: AppDeps, nav: Nav, app: CarApp, lang: Lang, toast: (String) -> Unit) {
    // Starting it again would not bring it over: it is already running on another screen. Ask instead.
    if (deps.screens.state.value.elsewhere(app.id) != null) {
        nav.gridOpen = false
        nav.elsewhereApp = app.id
        return
    }
    val failure = deps.screens.moveApp(app.id, Screens.MAIN)
    if (failure != null) {
        toast(tr(failure, lang))
        return
    }
    nav.openApp(app.id)
    toast("${tr("Opening", lang)} ${app.name.get(lang)} - ${tr("Main", lang)}")
}
