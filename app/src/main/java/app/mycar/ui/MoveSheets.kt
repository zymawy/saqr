package app.mycar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.core.AppComponent
import app.mycar.platform.STRIP_NEEDS_SHIZUKU
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.McSwitch
import app.mycar.ui.components.Muted
import app.mycar.ui.components.NoteLine
import app.mycar.ui.components.T
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.data.MAX_PINS
import app.mycar.ui.data.Screens
import app.mycar.ui.data.ScreensState
import app.mycar.ui.data.launcherRow
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.i18n.Lang
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

private const val PICK_RECENTS = 6

/** Said after a move that had to start the app again, so the user knows why it lost its place. */
val MOVED_BY_RESTART = k("Moved by restarting. Turn on Shizuku for a live move.")

/** What the user reads after a move: where it went, and how when it could not be done live. */
fun movedMessage(appName: String, screen: CarScreen, live: Boolean, lang: Lang): String {
    val moved = "$appName - ${tr("moved to", lang)} ${tr(screen.label, lang)}"
    return if (live) moved else "$moved. ${tr(MOVED_BY_RESTART, lang)}"
}

/**
 * Apps worth offering for a move to [target]: the ones running on some screen first, then favourites,
 * then recent ones. Whatever is already on the target is left out.
 */
fun movableApps(target: CarScreen, screens: ScreensState, pins: List<AppComponent>, recentPackages: List<String>, apps: List<CarApp>): List<CarApp> {
    val running = screens.appOn.filterKeys { it != target.id }.values.mapNotNull { id -> apps.firstOrNull { it.id == id && it.installed } }
    val rest = launcherRow(pins, recentPackages, apps, PICK_RECENTS)
    return (running + rest).distinctBy { it.id }.filterNot { screens.appOn[target.id] == it.id }.take(MAX_PINS + PICK_RECENTS)
}

/** Bottom sheet: pick the app to move to one screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoxScope.AppPickerSheet(target: CarScreen, choices: List<CarApp>, live: Boolean, onClose: () -> Unit, onPick: (CarApp) -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
    )
    val shape = RoundedCornerShape(40.dp)
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp).width(1500.dp).clip(shape).background(c.glass)
            .border(2.dp, Color.White.copy(alpha = 0.12f), shape).padding(36.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            T("${t("Send an app to")} ${t(target.label)}", Modifier.weight(1f), style = McType.h2.copy(fontSize = 40.sp))
            McButton(t("Cancel"), onClose, icon = McIcon.CLOSE)
        }
        if (!live) {
            val note = if (target.id == Screens.DRIVER_STRIP) t(STRIP_NEEDS_SHIZUKU)
            else t("Without Shizuku the app starts again on that screen and loses its place.")
            NoteLine(note, Modifier.fillMaxWidth())
        }
        if (choices.isEmpty()) Muted(t("No apps to send yet. Add favourites on Home."), style = McType.body)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            choices.forEach { app ->
                val name = app.name.get(lang)
                Column(
                    Modifier.width(168.dp).clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button) { onPick(app) }
                        .semantics(mergeDescendants = true) { contentDescription = "${tr("Send", lang)} $name" }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppIcon(app, 120.dp, round = true)
                    Muted(name, style = McType.small.copy(textAlign = TextAlign.Center), maxLines = 1)
                }
            }
        }
    }
}

/**
 * Bottom sheet: show a copy of Main on other screens, each with its own switch. A deliberate choice,
 * reached from the launcher's Mirror button; moving an app is the everyday action.
 */
@Composable
fun BoxScope.MirrorSheet(screens: ScreensState, onClose: () -> Unit, onToggle: (CarScreen, Boolean) -> Unit) {
    val c = Mc.colors
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
    )
    val shape = RoundedCornerShape(40.dp)
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp).width(1100.dp).clip(shape).background(c.glass)
            .border(2.dp, Color.White.copy(alpha = 0.12f), shape).padding(36.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            T(t("Mirror Main to"), Modifier.weight(1f), style = McType.h2.copy(fontSize = 40.sp))
            McButton(t("Close"), onClose, icon = McIcon.CLOSE)
        }
        NoteLine(t("A copy only: the same picture on both screens. To keep using Main for something else, move the app instead."), Modifier.fillMaxWidth())
        screens.screens.filter { it.id != Screens.MAIN && it.id != Screens.DRIVER_STRIP }.forEach { screen ->
            val on = screen.id in screens.mirrored
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                T(t(screen.label), Modifier.weight(1f), style = McType.rowTitle)
                McSwitch(on, "${t("Copy Main to")} ${t(screen.label)}", { onToggle(screen, !on) })
            }
        }
    }
}

/**
 * Asked before the floating button is hidden, wherever that is started from. It names every way to
 * bring the button back, so nobody is left without it.
 */
@Composable
fun BoxScope.HideButtonSheet(cornerLabel: String, onClose: () -> Unit, onHide: () -> Unit) {
    val c = Mc.colors
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
    )
    val shape = RoundedCornerShape(40.dp)
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp).width(1100.dp).clip(shape).background(c.glass)
            .border(2.dp, Color.White.copy(alpha = 0.12f), shape).padding(36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        T(t("Hide the Saqr button?"), style = McType.h2.copy(fontSize = 40.sp))
        Muted(t("Bring it back with:"), style = McType.body)
        NoteLine(t("Show, in the Saqr notification"), Modifier.fillMaxWidth())
        NoteLine("${t("A double tap in this corner of the screen")}: ${t(cornerLabel)}", Modifier.fillMaxWidth())
        NoteLine(t("The Show the Saqr button banner on Saqr Home"), Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            McButton(t("Cancel"), onClose, Modifier.weight(1f), icon = McIcon.CLOSE, kind = ButtonKind.Primary)
            McButton(t("Hide button"), onHide, Modifier.weight(1f), icon = McIcon.HIDE)
        }
    }
}
