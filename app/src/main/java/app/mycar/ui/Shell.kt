package app.mycar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.Badge
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.DialogAction
import app.mycar.ui.components.Ic
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McDialog
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.NoteLine
import app.mycar.ui.components.T
import app.mycar.ui.components.pressScale
import app.mycar.ui.data.ButtonPrefs
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.data.Corner
import app.mycar.ui.data.ScreensState
import app.mycar.ui.data.ShowMethod
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

/** Brand on the reading side, the six top tabs on the other. Shown on every page, Home included. */
@Composable
fun PageHeader(appName: String, current: Route, onGo: (Route) -> Unit) {
    val c = Mc.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Badge(McIcon.FALCON, 72.dp, soft = true)
        T(appName, style = McType.h1.copy(fontSize = 40.sp), maxLines = 1)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Route.TABS.forEach { tab ->
                val on = tab == current
                val shape = RoundedCornerShape(22.dp)
                // The current tab is marked quietly; the accent colour is kept for the one main action on a page.
                val fg = if (on) c.text else c.muted
                Row(
                    Modifier.heightIn(min = 72.dp).clip(shape).background(if (on) c.surface2 else Color.Transparent)
                        .border(2.dp, if (on) c.text.copy(alpha = 0.35f) else c.line, shape)
                        .clickable(role = Role.Tab) { onGo(tab) }.padding(horizontal = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ic(tab.icon, tint = fg)
                    T(t(tab.title), style = McType.bodyBold, color = fg, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun BoxScope.ToastHost(message: String?) {
    val c = Mc.colors
    AnimatedVisibility(
        message != null,
        Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp),
        enter = scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), initialScale = 0.88f) + fadeIn(),
        exit = fadeOut(),
    ) {
        Box(Modifier.clip(RoundedCornerShape(50.dp)).background(c.text).padding(horizontal = 38.dp, vertical = 20.dp)) {
            T(message.orEmpty(), style = McType.bodyBold, color = c.bg, maxLines = 2)
        }
    }
}

/** Bottom sheet: send the app in front on Main to one of the car's screens. [app] is shown when Saqr knows which one it is. */
@Composable
fun BoxScope.SendSheet(app: CarApp?, gestureNote: String?, screens: ScreensState, onClose: () -> Unit, onMover: () -> Unit, onSend: (CarScreen) -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
    )
    val shape = RoundedCornerShape(40.dp)
    AnimatedVisibility(
        true, Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp),
        enter = slideInVertically(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(),
    ) {
        Column(
            Modifier.width(1500.dp).clip(shape).background(c.glass).border(2.dp, Color.White.copy(alpha = 0.12f), shape).padding(36.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                if (app != null) AppIcon(app, 88.dp) else Badge(McIcon.SEND, 88.dp)
                Column(Modifier.weight(1f)) {
                    T(t("Send to screen"), style = McType.h2.copy(fontSize = 40.sp))
                    Muted(app?.name?.get(lang) ?: t("The app in front on the main screen"), style = McType.body)
                }
                McButton(t("Cancel"), onClose, icon = McIcon.CLOSE)
            }
            if (gestureNote != null) NoteLine("${t("Two-finger swipe")}: ${t(gestureNote)}", Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                screens.screens.forEach { screen ->
                    val here = app != null && screens.appOn[screen.id] == app.id
                    val tile = RoundedCornerShape(28.dp)
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        Modifier.weight(1f).pressScale(interaction).height(200.dp).clip(tile)
                            .background(if (here) c.accent.copy(alpha = 0.18f) else c.surface)
                            .border(2.dp, if (here) c.accent else c.line, tile)
                            .clickable(interaction, null, role = Role.Button) { onSend(screen) },
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Ic(McIcon.TV, 56.dp)
                        T(t(screen.label), style = McType.bodyBold, maxLines = 1)
                        Muted(screen.resolution, style = McType.tiny)
                    }
                }
            }
            McButton(t("Open screen mover"), onMover, Modifier.fillMaxWidth(), icon = McIcon.MIRROR, kind = ButtonKind.Ghost)
        }
    }
}

/**
 * Shown when the user opens an app that is already on another screen: go on using it there, or pull it
 * over to Main. Pulling it over takes a shell helper; without one the sheet says what to do instead.
 */
@Composable
fun BoxScope.ElsewhereSheet(app: CarApp, on: CarScreen, canBring: Boolean, onClose: () -> Unit, onOpenThere: () -> Unit, onBringHere: () -> Unit) {
    val c = Mc.colors
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
    )
    val shape = RoundedCornerShape(40.dp)
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp).width(1100.dp).clip(shape).background(c.glass)
            .border(2.dp, Color.White.copy(alpha = 0.12f), shape).padding(36.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            AppIcon(app, 88.dp)
            T("${app.name.get(LocalLang.current)} ${t("is on")} ${t(on.label)}", Modifier.weight(1f), style = McType.h2.copy(fontSize = 40.sp))
            McButton(t("Cancel"), onClose, icon = McIcon.CLOSE)
        }
        if (!canBring) NoteLine(t("To use it here, close it on that screen first."), Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            McButton(t("Open there"), onOpenThere, Modifier.weight(1f), icon = McIcon.TV, kind = ButtonKind.Primary)
            McButton(t("Bring it here"), onBringHere, Modifier.weight(1f), icon = McIcon.SEND, enabled = canBring)
        }
    }
}
