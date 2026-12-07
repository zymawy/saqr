package app.mycar.ui.screens

import android.graphics.ImageDecoder
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import app.mycar.ui.Nav
import app.mycar.ui.Route
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.Ic
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.T
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.data.SceneCard
import app.mycar.ui.data.Screens
import app.mycar.ui.data.ScreensState
import app.mycar.ui.data.Settings
import app.mycar.ui.data.Wallpaper
import app.mycar.ui.data.launcherRow
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.screens.player.PlayerButton
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MAX_PHOTO_PX = 2560
private const val HOME_RECENTS = 4
private const val CLOCK_TICK_MS = 5_000L

/** Runs a scene and reports it. Steps the car refuses (sound today) are named, the rest still apply. */
internal fun runScene(deps: AppDeps, card: SceneCard, lang: Lang, toast: (String) -> Unit) {
    val failed = deps.scenes.activate(card.id)
    val done = "${tr("Scene on", lang)}: ${card.name.get(lang)}"
    toast(if (failed.isEmpty()) done else "$done - ${tr(failed.first(), lang)}")
}

@Composable
fun rememberPhoto(uri: String?): ImageBitmap? {
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(null, uri) {
        value = uri?.let {
            withContext(Dispatchers.IO) {
                // A photo that was moved or cannot be decoded falls back to the plain background.
                runCatching {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, it.toUri())) { decoder, info, _ ->
                        // Never hold more pixels than the screen shows: a camera photo is many times larger.
                        decoder.setTargetSampleSize((maxOf(info.size.width, info.size.height) / MAX_PHOTO_PX).coerceAtLeast(1))
                    }.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return photo
}

/** Behind Home: a calm gradient, or the user's own photo under a veil that keeps the text readable. */
@Composable
fun HomeBackground(settings: Settings, modifier: Modifier = Modifier) {
    val c = Mc.colors
    val photo = rememberPhoto(settings.photoUri.takeIf { settings.wallpaper == Wallpaper.PHOTO })
    if (photo != null) {
        Box(modifier) {
            Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
        }
    } else {
        Box(modifier.background(Brush.verticalGradient(listOf(c.bg, c.surface, c.bg))))
    }
}

private fun greeting(hour: Int): String = when {
    hour < 12 -> k("Good morning")
    hour < 17 -> k("Good afternoon")
    else -> k("Good evening")
}

/**
 * Home at a glance: the time, the user's favourite and recent apps, and a few quick actions.
 * Cards with car data show only when there is data; missing readings live in My car, not here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(deps: AppDeps, settings: Settings, nav: Nav, apps: List<CarApp>, screens: ScreensState, onSend: (CarApp, CarScreen) -> Unit, onOpen: (CarApp) -> Unit) {
    val lang = LocalLang.current
    val fmt = LocalFmt.current
    val toast = LocalToast.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val car by deps.car.snapshot.collectAsState()
    val scenes by deps.scenes.scenes.collectAsState()
    val recentPackages by deps.systemNav.recentPackages.collectAsState()
    // The system clock, as it is: on the car it can be wrong, and Saqr does not correct it.
    val now by produceState(deps.car.now()) {
        while (true) {
            delay(CLOCK_TICK_MS)
            value = deps.car.now()
        }
    }
    val pins = settings.pins.ordered
    val row = launcherRow(pins, recentPackages, apps, HOME_RECENTS)
    val favourites = row.filter { it.component in pins }
    val recent = row - favourites.toSet()
    val today = car.trips.filter { it.date == now.toLocalDate() }

    val button by deps.button.state.collectAsState()
    Column(Modifier.fillMaxSize()) {
        // Hidden means the launcher is gone from every screen, so the way back is the first thing on Home.
        if (button.hidden) {
            val shape = RoundedCornerShape(30.dp)
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).clip(shape).background(Mc.colors.surface).border(2.dp, Mc.colors.accent, shape).padding(horizontal = 30.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Ic(McIcon.HIDE, 44.dp, tint = Mc.colors.accent)
                T(t("The Saqr button is hidden."), Modifier.weight(1f), style = McType.rowTitle)
                McButton(t("Show the Saqr button"), deps.button::show, icon = McIcon.CHECK, kind = ButtonKind.Primary)
            }
        }
    Row(Modifier.fillMaxSize().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(64.dp)) {
        Column(Modifier.width(720.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Muted("${t(greeting(now.hour))}, ${settings.nickname.get(lang)}", style = McType.body, maxLines = 1)
            val twentyFour = DateFormat.is24HourFormat(context)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val time = DateTimeFormatter.ofPattern(if (twentyFour) "HH:mm" else "h:mm", Locale.US).format(now)
                T(time, style = McType.hero.copy(fontSize = 190.sp, lineHeight = 200.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                if (!twentyFour) Muted(t(if (now.hour < 12) k("AM") else k("PM")), Modifier.padding(bottom = 34.dp), style = McType.h2)
            }
            Muted(fmt.date(now.toLocalDate(), "EEEE d MMMM"), style = McType.h2)
            deps.media?.let { NowPlaying(it, apps, Modifier.padding(top = 16.dp)) }
            if (today.isNotEmpty()) {
                val shape = RoundedCornerShape(30.dp)
                Row(
                    Modifier.padding(top = 30.dp).clip(shape).background(Mc.colors.surface).border(2.dp, Mc.colors.line, shape)
                        .clickable(role = Role.Button) { nav.go(Route.DASH) }.padding(horizontal = 30.dp, vertical = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ic(McIcon.ROUTE, 48.dp, tint = Mc.colors.muted)
                    Column {
                        Muted(t("Today's driving"), style = McType.small)
                        T("${fmt.dist(today.sumOf { it.km ?: 0.0 }, 1)} - ${fmt.dur(today.sumOf { it.minutes })}", style = McType.rowTitle)
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Muted(t("Favourites"), style = McType.small)
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                favourites.forEach { app -> AppTile(app, 136.dp, { onOpen(app) }) { nav.openSend(app.id) } }
                AddTile { nav.go(Route.SETTINGS) }
            }
            if (recent.isNotEmpty()) {
                Muted(t("Recent"), Modifier.padding(top = 18.dp), style = McType.small)
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    recent.forEach { app -> AppTile(app, 100.dp, { onOpen(app) }) { nav.openSend(app.id) } }
                }
            }
            Muted(t("Quick actions"), Modifier.padding(top = 18.dp), style = McType.small)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                McButton(t("Send to screen"), { nav.openSend() }, icon = McIcon.SEND)
                PlayerButton(t(Route.PLAYER.title), { nav.go(Route.PLAYER) }, icon = Route.PLAYER.icon)
                scenes.forEach { card ->
                    val name = card.name.get(lang)
                    McButton(if (lang == Lang.AR) "مشهد $name" else "$name scene", { runScene(deps, card, lang, toast) }, icon = card.icon)
                }
                McButton(t("All apps"), nav::openGrid, icon = McIcon.GRID)
                McButton(t("Running apps"), { nav.runningOpen = true }, icon = McIcon.WINDOW)
            }
            val cabin = screens.screens.filter { it.id != Screens.MAIN }
            if (cabin.isNotEmpty()) {
                Muted(t("Cabin"), Modifier.padding(top = 18.dp), style = McType.small)
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    cabin.forEach { screen ->
                        val main = screens.screens.firstOrNull { it.id == Screens.MAIN }
                        CabinCard(
                            screen, apps.firstOrNull { it.id == screens.appOn[screen.id] }, Modifier.weight(1f),
                            onPick = { nav.pickFor = screen.id },
                            onBack = { app -> if (main != null) onSend(app, main) },
                            onClose = { app ->
                                scope.launch {
                                    val failure = deps.screens.closeApp(app.component.packageName)
                                    toast(failure?.let { tr(it, lang) } ?: "${tr("Closed", lang)} ${app.name.get(lang)}")
                                }
                            },
                        )
                    }
                }
            }
        }
    }
    }
}

/**
 * One of the car's other screens: the app on it, a way to send another app there, and a way to bring
 * the current one back to Main. An empty screen offers only the first.
 */
@Composable
private fun CabinCard(screen: CarScreen, app: CarApp?, modifier: Modifier, onPick: () -> Unit, onBack: (CarApp) -> Unit, onClose: (CarApp) -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    val shape = RoundedCornerShape(30.dp)
    val name = t(screen.label)
    Column(
        modifier.clip(shape).background(c.surface).border(2.dp, c.line, shape).padding(22.dp).semantics { contentDescription = name },
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (app != null) AppIcon(app, 72.dp, round = true) else Box(Modifier.size(72.dp).clip(RoundedCornerShape(50)).border(2.dp, c.line, RoundedCornerShape(50)), contentAlignment = Alignment.Center) { Ic(McIcon.TV, 36.dp, tint = c.muted) }
            Column(Modifier.weight(1f)) {
                Muted(name, style = McType.small, maxLines = 1)
                T(app?.name?.get(lang) ?: t("Idle"), style = McType.rowTitle, maxLines = 1)
            }
        }
        McButton(t("Send an app here"), onPick, Modifier.fillMaxWidth(), icon = McIcon.SEND, small = true)
        if (app != null) McButton(t("Bring back to Main"), { onBack(app) }, Modifier.fillMaxWidth(), icon = McIcon.HOME, small = true)
        if (app != null) {
            val label = "${t("Close")} ${app.name.get(lang)}"
            McButton(t("Close"), { onClose(app) }, Modifier.fillMaxWidth().semantics { contentDescription = label }, icon = McIcon.CLOSE, small = true)
        }
    }
}

/** A real app icon with its name. Tap opens it on the main screen; a long press offers the other screens. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(app: CarApp, icon: Dp, onClick: () -> Unit, onLongClick: () -> Unit) {
    val name = app.name.get(LocalLang.current)
    Column(
        Modifier.width(icon + 32.dp).clip(RoundedCornerShape(26.dp))
            .combinedClickable(role = Role.Button, onLongClick = onLongClick, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = name }.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppIcon(app, icon, round = true)
        Muted(name, style = McType.small.copy(textAlign = TextAlign.Center), maxLines = 1)
    }
}

/** Leads to where favourites are chosen. */
@Composable
private fun AddTile(onClick: () -> Unit) {
    val c = Mc.colors
    val shape = RoundedCornerShape(50)
    Column(
        Modifier.width(168.dp).clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(136.dp).clip(shape).border(2.dp, c.line, shape), contentAlignment = Alignment.Center) { Ic(McIcon.PLUS, 52.dp, tint = c.muted) }
        Muted(t("Add"), style = McType.small)
    }
}

/** Stand-in page shown after the menu or grid launches an app on Main. */
@Composable
fun AppStandIn(app: CarApp?, onBack: () -> Unit, onHome: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (app != null) {
            AppIcon(app, 220.dp)
            T(app.name.get(LocalLang.current), style = McType.huge)
        } else {
            Box(Modifier.size(220.dp))
        }
        Muted(t("Opened on Main. Use the Saqr menu to come back."), style = McType.body)
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            McButton(t("Back"), onBack, icon = McIcon.BACK, flipIcon = true)
            McButton(t("Home"), onHome, icon = McIcon.HOME)
        }
    }
}
