package app.mycar.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.CardTitle
import app.mycar.ui.components.Ic
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.McSwitch
import app.mycar.ui.components.Muted
import app.mycar.ui.components.NoteLine
import app.mycar.ui.components.T
import app.mycar.ui.components.pressScale
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.data.Screens
import app.mycar.ui.data.ScreensState
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

private class NodeBox(val x: Dp, val y: Dp, val w: Dp, val h: Dp, val thin: Boolean = false)

/**
 * Where each display sits in the cabin, front of the car at the top. These are physical places:
 * the driver strip is on the left in every language.
 */
private val CABIN = mapOf(
    Screens.MAIN to NodeBox(372.dp, 70.dp, 256.dp, 150.dp),
    Screens.DRIVER_STRIP to NodeBox(92.dp, 104.dp, 272.dp, 78.dp, thin = true),
    Screens.REAR to NodeBox(250.dp, 400.dp, 500.dp, 125.dp),
    Screens.ROOF to NodeBox(300.dp, 575.dp, 400.dp, 225.dp),
)

/** Pick an app and tap a screen on the cabin map to move it there. Copying Main to a screen is a side option. */
@Composable
fun MoverScreen(deps: AppDeps, apps: List<CarApp>, screens: ScreensState, onSend: (CarApp, CarScreen) -> Unit) {
    val lang = LocalLang.current
    val toast = LocalToast.current
    val movable = apps.filter { it.installed }
    var pickedId by remember { mutableStateOf<String?>(null) }
    val picked = movable.firstOrNull { it.id == pickedId } ?: movable.firstOrNull()

    fun move(screen: CarScreen) {
        onSend(picked ?: return, screen)
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        McCard(Modifier.width(600.dp).fillMaxHeight()) {
            CardTitle("1. ${t("Pick an app")}", t("Only apps you installed are listed"))
            Column(Modifier.padding(top = 14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                movable.forEach { app ->
                    val on = app.id == picked?.id
                    val where = screens.screenOf(app.id)?.let { id -> screens.screens.firstOrNull { it.id == id } }
                    AppRow(app, on, if (where != null) "${t("On")} ${t(where.label)}" else t("Not on a screen")) { pickedId = app.id }
                }
            }
        }
        McCard(Modifier.weight(1f).fillMaxHeight()) {
            val name = picked?.name?.get(lang).orEmpty()
            CardTitle("2. ${t("Pick a target screen")}", "${t("Tap a screen on the cabin map to move")} $name")
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { CabinMap(apps, screens, picked, ::move) }
        }
        McCard(Modifier.width(620.dp).fillMaxHeight()) {
            CardTitle(t("Show a copy of Main on..."), t("A copy only: the same picture on both screens. To keep using Main for something else, move the app instead."))
            screens.screens.filter { it.id != Screens.MAIN && it.id != Screens.DRIVER_STRIP }.forEach { screen ->
                val on = screen.id in screens.mirrored
                Row(Modifier.heightIn(min = 96.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ic(McIcon.TV, 44.dp)
                    Column(Modifier.weight(1f)) {
                        T(t(screen.label), style = McType.bodyBold, maxLines = 1)
                        Muted(if (screen.viewOnly) "${screen.resolution} - ${t("View only")}" else screen.resolution, style = McType.small)
                    }
                    McSwitch(on, "${t("Copy Main to")} ${t(screen.label)}", {
                        val failure = deps.screens.setMirror(screen.id, !on)
                        toast(
                            failure?.let { tr(it, lang) }
                                ?: if (on) "${tr("Mirror off", lang)}: ${tr(screen.label, lang)}" else "${tr("Mirroring Main to", lang)} ${tr(screen.label, lang)}",
                        )
                    })
                }
            }
            Spacer(Modifier.height(10.dp))
            NoteLine(t("Off by default. Moving an app takes it off its old screen; a copy leaves it on Main."))
        }
    }
}

@Composable
private fun AppRow(app: CarApp, on: Boolean, where: String, onClick: () -> Unit) {
    val c = Mc.colors
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 104.dp).clip(shape)
            .background(if (on) c.accent.copy(alpha = 0.16f) else c.surface2)
            .border(2.dp, if (on) c.accent else Color.Transparent, shape)
            .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app, 76.dp)
        Column(Modifier.weight(1f)) {
            T(app.name.get(LocalLang.current), style = McType.bodyBold, maxLines = 1)
            Muted(where, style = McType.small, maxLines = 1)
        }
        if (on) Ic(McIcon.CHECK)
    }
}

private val DASHES = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))

@Composable
private fun CabinMap(apps: List<CarApp>, screens: ScreensState, picked: CarApp?, onMove: (CarScreen) -> Unit) {
    val c = Mc.colors
    val direction = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.padding(top = 10.dp).size(1000.dp, 830.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / 1000f
                val line = Stroke(4 * u)
                drawRoundRect(c.surface2, Offset(70 * u, 14 * u), Size(860 * u, 800 * u), CornerRadius(190 * u))
                drawRoundRect(c.line, Offset(70 * u, 14 * u), Size(860 * u, 800 * u), CornerRadius(190 * u), style = line)
                // Dashboard line, the two front seats, and the steering wheel on the driver (left) side.
                drawPath(Path().apply { moveTo(150 * u, 232 * u); quadraticTo(500 * u, 170 * u, 850 * u, 232 * u) }, c.line, style = line)
                val seat = c.muted.copy(alpha = 0.6f)
                drawRoundRect(seat, Offset(200 * u, 262 * u), Size(150 * u, 104 * u), CornerRadius(34 * u), style = Stroke(3 * u))
                drawRoundRect(seat, Offset(650 * u, 262 * u), Size(150 * u, 104 * u), CornerRadius(34 * u), style = Stroke(3 * u))
                drawCircle(seat, 26 * u, Offset(275 * u, 230 * u), style = Stroke(3 * u))
            }
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                Muted(t("Front of the car"), Modifier.align(Alignment.TopCenter).padding(top = 34.dp), style = McType.tiny)
            }
            screens.screens.forEach { screen ->
                val box = CABIN[screen.id] ?: return@forEach
                val app = apps.firstOrNull { it.id == screens.appOn[screen.id] && it.installed }
                val mirrored = screen.id in screens.mirrored
                val dashed = (app != null && app.id == picked?.id) || screen.id == Screens.ROOF
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    ScreenNode(screen, box, app, mirrored, dashed, tint = screen.id == Screens.ROOF) { onMove(screen) }
                }
            }
        }
    }
}

@Composable
private fun ScreenNode(screen: CarScreen, box: NodeBox, app: CarApp?, mirrored: Boolean, dashed: Boolean, tint: Boolean, onClick: () -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    val radius = 22.dp
    val shape = RoundedCornerShape(radius)
    val interaction = remember { MutableInteractionSource() }
    val label = "${t("Move to")} ${t(screen.label)}"
    val content: @Composable () -> Unit = {
        T(t(screen.label), style = if (box.thin) McType.sub.copy(fontWeight = FontWeight.Bold) else McType.bodyBold, maxLines = 1)
        if (!box.thin) Muted(screen.resolution, style = McType.tiny)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                mirrored -> {
                    Ic(McIcon.MIRROR, 40.dp)
                    if (!box.thin) T(t("Mirroring Main"), style = McType.small.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                }
                app != null -> {
                    AppIcon(app, 44.dp)
                    if (!box.thin) T(app.name.get(lang), style = McType.small.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                }
                else -> Muted(t("Idle"), style = McType.small.copy(fontSize = if (box.thin) 22.sp else 24.sp))
            }
            if (screen.viewOnly) Muted(t("View only"), style = McType.tiny, maxLines = 1)
        }
    }
    val base = Modifier.offset(box.x, box.y).size(box.w, box.h).pressScale(interaction).clip(shape)
        .background(if (tint) c.accent.copy(alpha = 0.1f).compositeOver(c.surface) else c.surface)
        .then(
            if (dashed) {
                Modifier.drawBehind {
                    val w = 3.dp.toPx()
                    drawRoundRect(c.line, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(radius.toPx()), style = Stroke(w, pathEffect = DASHES))
                }
            } else {
                Modifier.border(3.dp, c.line, shape)
            },
        )
        .clickable(interaction, null, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }
    if (box.thin) {
        Row(base.padding(horizontal = 12.dp), Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { content() }
    } else {
        Column(base, Arrangement.spacedBy(2.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { content() }
    }
}
