package app.mycar.ui.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.mycar.ui.components.Ic
import app.mycar.ui.components.McIcon
import kotlin.math.roundToInt

/** Which picture the collapsed button wears. */
enum class ButtonFace { SAQR, PHOTO }

/** One glass button of the ring. [note] is a short reason it is limited; the button is dimmed and the note read out. */
data class ClusterItem(val key: ClusterKey, val label: String, val icon: McIcon, val flipInRtl: Boolean = false, val note: String? = null) {
    val fullLabel: String get() = if (note == null) label else "$label - $note"
}

/** One app bubble of the row. [image] is the package icon; the glyph on [color] stands in without it. */
data class ClusterApp(val key: String, val label: String, val icon: McIcon, val color: Color, val image: ImageBitmap?)

private val SPRING = spring<Float>(dampingRatio = 0.7f, stiffness = 520f)
private const val ARRIVED = 0.95f
private val DISC = Color(0xFF1A1A1E)
private const val SHADOW = 12f

/** How much white is mixed into the glass: a touch for the ring, more for the app bubbles so icons stand out. */
private const val RING_TINT = 0.10f
private const val BUBBLE_TINT = 0.24f

/** Shadow drawn only outside the circle, so a see-through fill is not darkened from behind. */
private fun Modifier.softShadow(alpha: Float = 0.32f) = drawBehind {
    val r = size.minDimension / 2
    val outer = r + SHADOW.dp.toPx()
    val edge = r / outer
    val at = center + Offset(0f, 4.dp.toPx())
    drawCircle(
        Brush.radialGradient(0f to Color.Transparent, edge to Color.Transparent, edge to Color.Black.copy(alpha = alpha), 1f to Color.Transparent, center = at, radius = outer),
        outer, at,
    )
}

/** Touches count inside the drawn circle only, never in the corners of its square. */
private fun Modifier.roundHitArea() = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val radius = size.width / 2f
        if ((down.position - Offset(radius, size.height / 2f)).getDistance() > radius) down.consume()
    }
}

/**
 * The floating launcher: the centre button and, when [open], the cluster around it. It fills its host
 * and draws around ([centerX], [centerY]), so one composable serves the button-sized window and the
 * full-screen one. Positions are physical; they do not mirror in Arabic.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClusterMenu(
    open: Boolean,
    onToggle: () -> Unit,
    centerX: Float,
    centerY: Float,
    side: MenuSide,
    ring: List<ClusterItem>,
    apps: List<ClusterApp>,
    onItem: (ClusterKey) -> Unit,
    onApp: (String) -> Unit,
    onAppLongPress: (String) -> Unit,
    /** A long press on a ring button. Most have none; Close app and All apps open the running apps. */
    onItemLongPress: (ClusterKey) -> Unit = {},
    centerLabel: String,
    modifier: Modifier = Modifier,
    faded: Boolean = false,
    /** How dark the screen behind the open cluster gets, 0 for not at all. */
    dim: Float = 0f,
    /** A picture of the screen for the glass buttons to refract; without one they are frosted. */
    backdrop: GlassBackdrop? = null,
    /** Null when the centre button is drawn elsewhere, as over other apps where it has a window of its own. */
    centerFace: (@Composable () -> Unit)?,
) {
    val direction = LocalLayoutDirection.current
    val slots = remember(side, centerX, centerY, apps.size) { ClusterLayout.compute(side, centerX, centerY, apps.size) }
    val settle by animateFloatAsState(if (open) 1f else 0f, tween(220), label = "settle")
    Box(modifier.fillMaxSize()) {
        if (settle > 0f) {
            // A tap outside closes the cluster, but only a tap that began after it had finished opening:
            // the press that opened it, or one aimed at a button that has not landed, must never close it.
            // Nothing is drawn here unless [dim] is set.
            val settled by rememberUpdatedState(settle >= 0.99f)
            val close by rememberUpdatedState(onToggle)
            val taps = if (open) {
                Modifier.pointerInput(Unit) {
                    var began = false
                    detectTapGestures(onPress = { began = settled }, onTap = { if (began && settled) close() })
                }
            } else {
                Modifier
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim * settle)).then(taps))
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.fillMaxSize()) {
                ring.forEach { item ->
                    val slot = slots.ring.getValue(item.key)
                    key(item.key) {
                        Flying(slot, slots.center, open, item.fullLabel, dim = item.note != null, onClick = { onItem(item.key) }, onLongClick = { onItemLongPress(item.key) }) {
                            if (item.key == ClusterKey.OWNER) {
                                Box(Modifier.fillMaxSize().softShadow().clip(CircleShape).background(MenuColors.owner), contentAlignment = Alignment.Center) {
                                    Ic(item.icon, (slot.size * 0.62f).dp, tint = Color.White)
                                }
                            } else {
                                // Liquid glass with a white icon. The rim and highlight come from the glass itself.
                                Box(Modifier.fillMaxSize().softShadow(0.22f).liquidGlass(backdrop, RING_TINT), contentAlignment = Alignment.Center) {
                                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                                        Ic(item.icon, (slot.size * 0.46f).dp, tint = Color.White, flip = item.flipInRtl)
                                    }
                                }
                            }
                        }
                    }
                }
                apps.forEachIndexed { i, app ->
                    key(app.key) {
                        Flying(slots.row[i], slots.center, open, app.label, dim = false, onClick = { onApp(app.key) }, onLongClick = { onAppLongPress(app.key) }) {
                            Box(Modifier.fillMaxSize().softShadow().liquidGlass(backdrop, BUBBLE_TINT), contentAlignment = Alignment.Center) {
                                val inner = Modifier.size((ClusterLayout.BUBBLE * 0.66f).dp).clip(CircleShape)
                                if (app.image != null) {
                                    Image(app.image, null, inner, contentScale = ContentScale.Crop)
                                } else {
                                    Box(inner.background(app.color), contentAlignment = Alignment.Center) { Ic(app.icon, (ClusterLayout.BUBBLE * 0.36f).dp, tint = Color.White) }
                                }
                            }
                        }
                    }
                }
                if (centerFace != null) {
                    val c = slots.center
                    Box(Modifier.offset((c.x - c.size / 2).dp, (c.y - c.size / 2).dp).size(c.size.dp)) {
                        ClusterButton(centerLabel, faded && !open, onToggle, face = centerFace)
                    }
                }
            }
        }
    }
}

/**
 * The launcher's centre button, filling its host. Over other apps it lives alone in a window of its own size.
 * It answers a tap only. Holding it does nothing here, on purpose: a held finger is the start of a drag,
 * and the button must never disappear because someone rested a finger on it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClusterButton(label: String, faded: Boolean, onClick: () -> Unit, idleAlpha: Float = 0.4f, face: @Composable () -> Unit) {
    // Fading is slow and gentle; coming back is instant, so the button is solid before the tap lands.
    val rest by animateFloatAsState(if (faded) 1f else 0f, if (faded) tween(450) else snap(), label = "idle")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(ClusterLayout.CENTER_SIZE.dp)
                .graphicsLayer {
                    alpha = lerp(1f, idleAlpha, rest)
                    val shrink = lerp(1f, IdleFade.IDLE_SCALE, rest)
                    scaleX = shrink
                    scaleY = shrink
                }
                .roundHitArea()
                // The empty long press is deliberate: without it, letting go after a long hold would count as a tap.
                .combinedClickable(role = Role.Button, onLongClick = {}, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().softShadow(0.4f).clip(CircleShape), contentAlignment = Alignment.Center) { face() }
        }
    }
}

/** A round button that springs out from the centre to its slot, and takes taps only once it has landed. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Flying(slot: Slot, from: Slot, open: Boolean, label: String, dim: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)?, face: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        arrived = false
        progress.animateTo(if (open) 1f else 0f, SPRING) { if (open && value >= ARRIVED) arrived = true }
    }
    if (progress.value <= 0.01f) return
    val density = LocalDensity.current
    fun px(v: Float) = with(density) { v.dp.toPx() }
    val half = px(slot.size) / 2
    Box(
        Modifier
            .offset { IntOffset((lerp(px(from.x), px(slot.x), progress.value) - half).roundToInt(), (lerp(px(from.y), px(slot.y), progress.value) - half).roundToInt()) }
            .graphicsLayer {
                val v = progress.value
                alpha = v.coerceIn(0f, 1f) * if (dim) 0.55f else 1f
                scaleX = 0.2f + 0.8f * v
                scaleY = 0.2f + 0.8f * v
            }
            .size(slot.size.dp)
            .roundHitArea()
            .combinedClickable(enabled = open && arrived, role = Role.Button, onLongClick = onLongClick, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { face() }
}

/** Fixed launcher colours: it sits over other apps, so it does not follow Saqr's light or dark theme. */
object MenuColors {
    val disc = DISC
    val owner = Color(0xFFE8A33D)
}
