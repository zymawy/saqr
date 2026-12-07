package app.mycar.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.ui.data.CarApp
import app.mycar.ui.i18n.L10n
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

/** Shows a short message at the bottom of the screen. */
val LocalToast = staticCompositionLocalOf<(String) -> Unit> { {} }

const val DISABLED_ALPHA = 0.45f

@Composable
fun T(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = McType.body,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
) = Text(text, modifier, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, style: TextStyle = McType.sub, maxLines: Int = Int.MAX_VALUE) =
    T(text, modifier, style, Mc.colors.muted, maxLines)

@Composable
fun McCard(modifier: Modifier = Modifier, padding: Dp = 32.dp, content: @Composable ColumnScope.() -> Unit) {
    val c = Mc.colors
    val shape = RoundedCornerShape(30.dp)
    Column(modifier.clip(shape).background(c.surface).border(2.dp, c.line, shape).padding(padding), content = content)
}

@Composable
fun CardTitle(title: String, sub: String? = null, modifier: Modifier = Modifier) = Column(modifier) {
    T(title, style = McType.h2)
    if (sub != null) Muted(sub)
}

/** Spring press feedback shared by buttons and tiles. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.96f): Modifier {
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (isPressed) pressed else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

enum class ButtonKind { Default, Primary, Danger, Ghost }

@Composable
fun McButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: McIcon? = null,
    kind: ButtonKind = ButtonKind.Default,
    small: Boolean = false,
    enabled: Boolean = true,
    flipIcon: Boolean = false,
) {
    val c = Mc.colors
    val bg = when (kind) {
        ButtonKind.Primary -> c.accent
        ButtonKind.Danger -> c.bad
        ButtonKind.Ghost -> Color.Transparent
        ButtonKind.Default -> c.surface2
    }
    val fg = when (kind) {
        ButtonKind.Primary -> c.accentInk
        ButtonKind.Danger -> Color.White
        else -> c.text
    }
    val border = if (kind == ButtonKind.Primary || kind == ButtonKind.Danger) Color.Transparent else c.line
    val shape = RoundedCornerShape(20.dp)
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .pressScale(interaction)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .heightIn(min = if (small) 64.dp else 72.dp)
            .clip(shape).background(bg).border(2.dp, border, shape)
            .clickable(interaction, LocalIndication.current, enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (small) 24.dp else 32.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Ic(icon, if (small) 30.dp else 38.dp, tint = fg, flip = flipIcon)
        T(text, style = if (small) McType.label else McType.bodyBold, color = fg, maxLines = 1)
    }
}

enum class Tone { Neutral, Accent, Good, Warn, Bad }

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, icon: McIcon? = null, tone: Tone = Tone.Neutral) {
    val c = Mc.colors
    val fg = when (tone) {
        Tone.Neutral -> c.muted
        Tone.Accent -> c.accentInk
        Tone.Good -> c.good
        Tone.Warn -> c.warn
        Tone.Bad -> c.bad
    }
    Row(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(30.dp))
            .background(if (tone == Tone.Accent) c.accent else c.surface2).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Ic(icon, 26.dp, tint = fg)
        T(text, style = McType.small.copy(fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
    }
}

data class SegOption(val label: String, val icon: McIcon? = null)

/** Single choice control. Each option is a 64 target; the chosen one is filled with the accent. */
@Composable
fun Segmented(
    options: List<SegOption>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    background: Color = Mc.colors.surface2,
    label: String? = null,
) {
    val c = Mc.colors
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier.alpha(if (enabled) 1f else DISABLED_ALPHA).clip(shape).background(background).border(2.dp, c.line, shape)
            .padding(6.dp).selectableGroup().semantics { if (label != null) contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEachIndexed { i, option ->
            val on = i == selected
            val fg = if (on) c.accentInk else c.muted
            Row(
                Modifier.defaultMinSize(64.dp, 64.dp).clip(RoundedCornerShape(17.dp))
                    .background(if (on) c.accent else Color.Transparent)
                    .selectable(on, enabled, Role.RadioButton) { onSelect(i) }
                    .padding(horizontal = 26.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (option.icon != null) Ic(option.icon, 32.dp, tint = fg)
                T(option.label, style = McType.bodyBold, color = fg, maxLines = 1)
            }
        }
    }
}

private val ON_TEXT = L10n("On", "تشغيل")
private val OFF_TEXT = L10n("Off", "إيقاف")

/** Switch that also spells its state, so it reads at a glance. */
@Composable
fun McSwitch(on: Boolean, label: String, onToggle: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Mc.colors
    val shape = RoundedCornerShape(40.dp)
    val bias by animateFloatAsState(if (on) 1f else -1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "thumb")
    Box(
        modifier.size(176.dp, 72.dp).alpha(if (enabled) 1f else DISABLED_ALPHA).clip(shape)
            .background(if (on) c.accent else Color.Transparent)
            .border(3.dp, if (on) c.accent else c.muted, shape)
            .toggleable(on, enabled, Role.Switch) { onToggle() }
            .semantics { contentDescription = label }
            .padding(horizontal = 8.dp),
    ) {
        T(
            (if (on) ON_TEXT else OFF_TEXT).get(LocalLang.current),
            Modifier.align(if (on) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 12.dp),
            style = McType.sub.copy(fontWeight = FontWeight.ExtraBold),
            color = if (on) c.accentInk else c.text,
        )
        Box(Modifier.align(BiasAlignment(bias, 0f)).size(50.dp).clip(CircleShape).background(if (on) c.accentInk else c.text))
    }
}

/** Rounded app tile: the app colour under a light-to-dark sheen, glyph on top. */
@Composable
fun IconTile(icon: McIcon, color: Color, size: Dp, modifier: Modifier = Modifier, ink: Color = Color.White, round: Boolean = false) {
    Box(
        modifier.size(size).clip(if (round) CircleShape else RoundedCornerShape(26)).background(color)
            .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.Black.copy(alpha = 0.2f)))),
        contentAlignment = Alignment.Center,
    ) { Ic(icon, size * 0.56f, tint = ink) }
}

@Composable
fun AppIcon(app: CarApp, size: Dp, modifier: Modifier = Modifier, round: Boolean = false) {
    val image = app.image
    if (image != null) {
        // Package icons arrive already cut to one circle, so they look the same everywhere.
        Image(image, null, modifier.size(size).clip(CircleShape))
    } else {
        IconTile(app.icon, Color(app.color), size, modifier, round = round)
    }
}

/** Accent square with a glyph: card and scene badges. */
@Composable
fun Badge(icon: McIcon, size: Dp, modifier: Modifier = Modifier, soft: Boolean = false) {
    val c = Mc.colors
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.29f)).background(if (soft) c.surface2 else c.accent),
        contentAlignment = Alignment.Center,
    ) { Ic(icon, size * 0.6f, tint = if (soft) c.accent else c.accentInk) }
}

/** Info line (how to undo, hints) or, with [warn], a warning line. */
@Composable
fun NoteLine(text: String, modifier: Modifier = Modifier, warn: Boolean = false) {
    val c = Mc.colors
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(if (warn) c.warn.copy(alpha = 0.16f) else c.surface2)
            .padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Ic(if (warn) McIcon.WARN else McIcon.INFO, tint = if (warn) c.warn else c.muted)
        T(
            text, Modifier.weight(1f),
            style = if (warn) McType.sub.copy(fontSize = 27.sp, fontWeight = FontWeight.Bold) else McType.sub,
            color = if (warn) c.warn else c.muted,
        )
    }
}

/** Label and value on one line, divided from the row above. */
@Composable
fun StatLine(label: String, value: String, modifier: Modifier = Modifier, first: Boolean = false) {
    Column(modifier) {
        if (!first) Divider()
        Row(Modifier.heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically) {
            T(label, Modifier.weight(1f), color = Mc.colors.muted)
            T(value, style = McType.rowTitle.copy(fontSize = 34.sp))
        }
    }
}

@Composable
fun Divider(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(2.dp).background(Mc.colors.line))
