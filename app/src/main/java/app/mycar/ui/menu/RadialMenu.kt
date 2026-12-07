package app.mycar.ui.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.mycar.ui.components.Ic
import app.mycar.ui.components.IconTile
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.T
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class MenuItemKind { SYSTEM, APP, SEND }

data class MenuItem(
    val key: String,
    val label: String,
    val icon: McIcon,
    val kind: MenuItemKind,
    val color: Color = Color.Unspecified,
    /** The package icon for a real app; the glyph and colour are used without it. */
    val image: ImageBitmap? = null,
    /** Back arrows mirror in Arabic; everything else keeps its drawing. */
    val flipInRtl: Boolean = false,
    /** Short reason the item is limited, for example "enable in setup". Shown with the name, item dimmed. */
    val note: String? = null,
) {
    val fullLabel: String get() = if (note == null) label else "$label - $note"
}

private const val STAGGER_MS = 16L
private const val TIP_MS = 1600L

/** Spring progress from which an item counts as in place and starts taking taps. */
private const val ARRIVED = 0.95f

/** Compact buttons: fill opacity and shadow reach in design units. Tune on the car's screen. */
private const val GLASS_FILL = 0.4f
private const val GLASS_SHADOW = 14f
private val ITEM_SPRING = spring<Float>(dampingRatio = 0.62f, stiffness = 420f)

/** Faded tab: what the button shrinks to after sitting idle. The touch area stays 64 wide. */
private const val TAB_WIDTH = 20f
private const val TAB_TOUCH = 64f

/**
 * The floating menu as a self-contained layer: centre button plus spring-animated items.
 * It fills its host and positions itself physically, so the same composable works inside the app
 * and, later, inside the overlay window. [side] never follows the layout direction.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RadialMenu(
    open: Boolean,
    onToggle: () -> Unit,
    system: List<MenuItem>,
    pins: List<MenuItem>,
    send: MenuItem?,
    onItem: (MenuItem) -> Unit,
    centerLabel: String,
    modifier: Modifier = Modifier,
    style: MenuStyle = MenuStyle.COMPACT,
    side: MenuSide = MenuSide.LEFT,
    iconSize: Float = 96f,
    anchorFraction: Float = 700f / 1440f,
    faded: Boolean = false,
    onWake: () -> Unit = {},
    onCenterLongPress: () -> Unit = {},
) {
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = maxWidth.value
        val height = maxHeight.value
        val layout = remember(style, side, width, height, anchorFraction, system.size, pins.size, send != null, iconSize) {
            RadialLayout.compute(style, side, width, height, height * anchorFraction, system.size, pins.size, send != null, iconSize)
        }
        val items = system + pins + listOfNotNull(send)
        var tip by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(tip) {
            if (tip != null) {
                delay(TIP_MS)
                tip = null
            }
        }
        LaunchedEffect(open) { if (!open) tip = null }

        val scrim by animateFloatAsState(if (open) 0.5f else 0f, tween(250), label = "scrim")
        if (scrim > 0f) {
            // While the menu is still opening the scrim swallows taps: one aimed at a button that has not landed must not close the menu.
            val settled = open && scrim >= 0.49f
            val interaction = remember { MutableInteractionSource() }
            // No tap target while closing, so the page underneath answers at once.
            val taps = if (open) Modifier.clickable(interaction, null) { if (settled) onToggle() } else Modifier
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim)).then(taps))
        }
        // Positions below are physical. Text and icons inside each item get the real direction back.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val slot = layout.items[i]
                    key(item.key) {
                        MenuItemView(
                            item, slot, layout.center, i, open, style, side, direction,
                            showTip = tip == item.key,
                            onClick = { onItem(item) },
                            onLongClick = { tip = item.key },
                        )
                    }
                }
                CenterButton(layout.center, width, side, open, faded, centerLabel, onToggle, onWake, onCenterLongPress)
            }
        }
    }
}

/** Places the content so that its ([fx], [fy]) point sits at the given pixel position. Takes no space itself. */
private fun Modifier.at(x: () -> Float, y: () -> Float, fx: Float, fy: Float = 0.5f) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(0, 0) {
        placeable.place((x() - placeable.width * fx).roundToInt().coerceAtLeast(0), (y() - placeable.height * fy).roundToInt())
    }
}

/**
 * Makes the touch target the circle that is drawn, not its bounding square: a press in a corner is
 * swallowed, so it can never reach this button or a neighbour whose square overlaps it.
 */
private fun Modifier.roundHitArea() = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val radius = size.width / 2f
        if ((down.position - Offset(radius, size.height / 2f)).getDistance() > radius) down.consume()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MenuItemView(
    item: MenuItem,
    slot: Slot,
    center: Slot,
    index: Int,
    open: Boolean,
    style: MenuStyle,
    side: MenuSide,
    direction: LayoutDirection,
    showTip: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    // Taps count only once the item has arrived: a moving target under a finger is a wrong action waiting to happen.
    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        arrived = false
        if (open) delay(index * STAGGER_MS)
        progress.animateTo(if (open) 1f else 0f, ITEM_SPRING) { if (open && value >= ARRIVED) arrived = true }
    }
    val visible by remember { derivedStateOf { progress.value > 0.01f } }
    if (!visible) return

    val density = LocalDensity.current
    fun px(v: Float) = with(density) { v.dp.toPx() }
    val fromX = px(center.x)
    val fromY = px(center.y)
    val toX = px(slot.x)
    val toY = px(slot.y)
    val half = px(slot.size) / 2
    Box(
        Modifier
            .offset { IntOffset((lerp(fromX, toX, progress.value) - half).roundToInt(), (lerp(fromY, toY, progress.value) - half).roundToInt()) }
            .graphicsLayer {
                val v = progress.value
                alpha = v.coerceIn(0f, 1f) * if (item.note == null) 1f else 0.6f
                scaleX = 0.2f + 0.8f * v
                scaleY = 0.2f + 0.8f * v
            }
            .size(slot.size.dp)
            .roundHitArea()
            .combinedClickable(enabled = open && arrived, role = Role.Button, onLongClick = onLongClick, onClick = onClick)
            .semantics { contentDescription = item.fullLabel },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides direction) { ItemFace(item, slot.size, style) }
    }

    val labeled = style == MenuStyle.LABELED
    if (labeled || showTip) {
        val away = if (side == MenuSide.LEFT) 1f else -1f
        val x = if (labeled) toX + away * (half + px(16f)) else toX
        val y = if (labeled) toY else toY - half - px(12f)
        val fx = if (!labeled) 0.5f else if (side == MenuSide.LEFT) 0f else 1f
        Box(Modifier.at({ x }, { y }, fx, if (labeled) 0.5f else 1f).graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) { LabelPill(item.fullLabel) }
        }
    }
}

@Composable
private fun ItemFace(item: MenuItem, size: Float, style: MenuStyle) {
    val c = Mc.colors
    val flip = item.flipInRtl
    if (style == MenuStyle.COMPACT) {
        // Glass circle, icon only. The name is the content description and the long-press tip.
        // Glass without blur: a see-through fill, a thin light rim and a shadow drawn only outside the circle,
        // so the shadow does not darken the fill from behind.
        Box(
            Modifier.fillMaxSize()
                .drawBehind {
                    val r = this.size.minDimension / 2
                    val outer = r + GLASS_SHADOW.dp.toPx()
                    val edge = r / outer
                    drawCircle(
                        Brush.radialGradient(
                            0f to Color.Transparent, edge to Color.Transparent, edge to Color.Black.copy(alpha = 0.3f), 1f to Color.Transparent,
                            center = center + Offset(0f, 4.dp.toPx()), radius = outer,
                        ),
                        outer, center + Offset(0f, 4.dp.toPx()),
                    )
                }
                .clip(CircleShape).background(c.glass.copy(alpha = GLASS_FILL)).border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            when (item.kind) {
                MenuItemKind.APP -> AppFace(item, (size * 0.68f).dp, CircleShape)
                MenuItemKind.SEND -> Ic(item.icon, (size * 0.48f).dp, tint = c.accent)
                MenuItemKind.SYSTEM -> Ic(item.icon, (size * 0.48f).dp, tint = c.text, flip = flip)
            }
        }
        return
    }
    when (item.kind) {
        MenuItemKind.APP -> AppFace(item, size.dp, RoundedCornerShape(26), Modifier.shadow(12.dp, RoundedCornerShape(26)))
        MenuItemKind.SEND -> Box(
            Modifier.fillMaxSize().shadow(12.dp, CircleShape).clip(CircleShape).background(c.accent),
            contentAlignment = Alignment.Center,
        ) { Ic(item.icon, 48.dp, tint = c.accentInk) }
        MenuItemKind.SYSTEM -> Box(
            Modifier.fillMaxSize().shadow(12.dp, CircleShape).clip(CircleShape).background(c.surface).border(2.dp, c.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Ic(item.icon, 46.dp, tint = c.text, flip = flip) }
    }
}

@Composable
private fun AppFace(item: MenuItem, size: Dp, shape: Shape, modifier: Modifier = Modifier) {
    val image = item.image
    if (image != null) {
        Image(image, null, modifier.size(size).clip(shape))
    } else {
        IconTile(item.icon, item.color, size, modifier, round = shape == CircleShape)
    }
}

@Composable
private fun LabelPill(text: String) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier.widthIn(max = 520.dp).clip(shape).background(Mc.colors.glass)
            .border(2.dp, Color.White.copy(alpha = 0.12f), shape).padding(horizontal = 22.dp, vertical = 8.dp),
    ) { T(text, style = McType.label, maxLines = 1) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CenterButton(
    center: Slot,
    hostWidth: Float,
    side: MenuSide,
    open: Boolean,
    faded: Boolean,
    label: String,
    onToggle: () -> Unit,
    onWake: () -> Unit,
    onLongPress: () -> Unit,
) {
    val c = Mc.colors
    val isTab = faded && !open
    val tab by animateFloatAsState(if (isTab) 1f else 0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow), label = "tab")
    val turn by animateFloatAsState(if (open) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "turn")
    val left = side == MenuSide.LEFT
    val touchWidth = lerp(center.size, TAB_TOUCH, tab)
    val edgeX = if (left) TAB_TOUCH / 2 else hostWidth - TAB_TOUCH / 2
    val x = lerp(center.x, edgeX, tab)
    Box(
        Modifier.offset((x - touchWidth / 2).dp, (center.y - center.size / 2).dp).size(touchWidth.dp, center.size.dp)
            .combinedClickable(role = Role.Button, onLongClick = onLongPress, onClick = { if (isTab) onWake() else onToggle() })
            .semantics { contentDescription = label },
        contentAlignment = if (left) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Box(
            Modifier.size(lerp(center.size, TAB_WIDTH, tab).dp, center.size.dp)
                .drawBehind { drawCircle(Color.White.copy(alpha = 0.1f * (1 - tab)), size.minDimension / 2 + 8.dp.toPx()) }
                .shadow((18 * (1 - tab)).dp, CircleShape)
                .clip(CircleShape)
                .background(c.accent.copy(alpha = lerp(1f, 0.45f, tab))),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.alpha(1 - tab).graphicsLayer { rotationZ = 90f * turn }, contentAlignment = Alignment.Center) {
                Ic(McIcon.CAR, 60.dp, Modifier.graphicsLayer { alpha = 1 - turn; scaleX = 1 - 0.6f * turn; scaleY = 1 - 0.6f * turn }, tint = c.accentInk)
                Ic(McIcon.CLOSE, 56.dp, Modifier.graphicsLayer { alpha = turn; scaleX = 0.4f + 0.6f * turn; scaleY = 0.4f + 0.6f * turn }, tint = c.accentInk)
            }
        }
    }
}
