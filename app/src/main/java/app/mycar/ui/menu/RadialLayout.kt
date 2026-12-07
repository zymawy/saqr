package app.mycar.ui.menu

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Physical side of the screen. It does not flip in Arabic: the driver sits on the left. */
enum class MenuSide { LEFT, RIGHT }

enum class MenuStyle { COMPACT, LABELED }

/** A round touch target: centre and diameter, in design units from the top-left of the host. */
data class Slot(val x: Float, val y: Float, val size: Float)

data class MenuLayout(
    val center: Slot,
    val system: List<Slot>,
    val pins: List<Slot>,
    val send: Slot?,
) {
    val items: List<Slot> get() = system + pins + listOfNotNull(send)
}

/** Pure placement maths for the floating menu, kept free of Compose so it runs in plain unit tests. */
object RadialLayout {
    const val MIN_TARGET = 64f
    const val CENTER_SIZE = 128f
    const val COMPACT_GAP = 16f
    const val LABELED_GAP = 20f
    const val LABELED_MIN_GAP = 16f

    /** Centre of the floating button, measured from its screen edge. */
    const val EDGE_INSET = 84f
    private const val MARGIN = 16f

    /** Space kept clear above and below the labeled arc, as in the mockup (1060 of 1440). */
    private const val LABELED_V_MARGIN = 190f
    private const val ARC_BULGE = 80f
    private const val RING_STEP_DEG = 60.0

    fun compute(
        style: MenuStyle,
        side: MenuSide,
        width: Float,
        height: Float,
        anchorY: Float,
        systemCount: Int,
        pinCount: Int,
        hasSend: Boolean,
        wantedSize: Float,
    ): MenuLayout {
        require(systemCount >= 0 && pinCount >= 0) { "Item counts must be nonnegative" }
        val left = when (style) {
            MenuStyle.COMPACT -> compact(width, height, anchorY, systemCount, pinCount + if (hasSend) 1 else 0, wantedSize)
            MenuStyle.LABELED -> labeled(height, anchorY, systemCount + pinCount + if (hasSend) 1 else 0, wantedSize)
        }
        val placed = if (side == MenuSide.LEFT) left else left.map { it.copy(x = width - it.x) }
        val system = placed.subList(1, 1 + systemCount)
        val pins = placed.subList(1 + systemCount, 1 + systemCount + pinCount)
        return MenuLayout(placed.first(), system, pins, if (hasSend) placed.last() else null)
    }

    /** Vertical arc with even spacing, so the text pills beside the items never collide. Centre first. */
    private fun labeled(height: Float, anchorY: Float, count: Int, wantedSize: Float): List<Slot> {
        val maxSpan = height - 2 * LABELED_V_MARGIN
        val perItem = if (count > 1) floor(maxSpan / (count - 1)) else maxSpan
        var gap = LABELED_GAP
        var size = min(wantedSize, perItem - gap)
        if (size < MIN_TARGET) {
            // Many items: keep the 64 target and give up some of the gap instead.
            size = MIN_TARGET
            gap = max(LABELED_MIN_GAP, perItem - size)
        }
        val step = size + gap
        val span = (count - 1).coerceAtLeast(0) * step
        val radius = span / 2 + ARC_BULGE
        val cy = clampY(anchorY, height, max(span / 2 + size / 2, CENTER_SIZE / 2))
        val items = (0 until count).map { i ->
            val dy = -span / 2 + i * step
            Slot(EDGE_INSET + sqrt(radius * radius - dy * dy), cy + dy, size)
        }
        return listOf(Slot(EDGE_INSET, cy, CENTER_SIZE)) + items
    }

    /** Tight ring of system buttons around the centre, pinned apps in one row away from the edge. Centre first. */
    private fun compact(width: Float, height: Float, anchorY: Float, ringCount: Int, rowCount: Int, wantedSize: Float): List<Slot> {
        var size = max(wantedSize, MIN_TARGET)
        while (size > MIN_TARGET && compactRight(size, ringCount, rowCount) > width - MARGIN) size = max(MIN_TARGET, size - 4f)
        val pitch = size + COMPACT_GAP
        val ring = ringOffsets(size, ringCount)
        val radius = ring.maxOfOrNull { max(kotlin.math.abs(it.second), CENTER_SIZE / 2) } ?: (CENTER_SIZE / 2)
        val cy = clampY(anchorY, height, max(radius + size / 2, CENTER_SIZE / 2))
        val rowStart = rowStart(size, ring)
        val ringSlots = ring.map { (dx, dy) -> Slot(EDGE_INSET + dx, cy + dy, size) }
        val rowSlots = (0 until rowCount).map { i -> Slot(EDGE_INSET + rowStart + i * pitch, cy, size) }
        return listOf(Slot(EDGE_INSET, cy, CENTER_SIZE)) + ringSlots + rowSlots
    }

    /** Ring offsets from the centre, spread over the half plane away from the edge (never behind the button). */
    private fun ringOffsets(size: Float, count: Int): List<Pair<Float, Float>> {
        if (count == 0) return emptyList()
        val pitch = size + COMPACT_GAP
        val stepDeg = if (count > 1) min(RING_STEP_DEG, 180.0 / (count - 1)) else RING_STEP_DEG
        val step = stepDeg * PI / 180
        val forNeighbours = if (count > 1) pitch / (2 * sin(step / 2)) else 0.0
        val radius = max(forNeighbours, (CENTER_SIZE / 2 + size / 2 + COMPACT_GAP).toDouble())
        val start = -step * (count - 1) / 2
        return (0 until count).map { i ->
            val angle = start + i * step
            (radius * cos(angle)).toFloat() to (radius * sin(angle)).toFloat()
        }
    }

    /** First row slot: as close to the centre as the ring and the centre button allow. */
    private fun rowStart(size: Float, ring: List<Pair<Float, Float>>): Float {
        val pitch = size + COMPACT_GAP
        val pastCentre = CENTER_SIZE / 2 + size / 2 + COMPACT_GAP
        val pastRing = ring.filter { kotlin.math.abs(it.second) < pitch }
            .maxOfOrNull { (dx, dy) -> dx + sqrt(pitch * pitch - dy * dy) } ?: 0f
        return max(pastCentre, pastRing)
    }

    private fun compactRight(size: Float, ringCount: Int, rowCount: Int): Float {
        val ring = ringOffsets(size, ringCount)
        val ringRight = ring.maxOfOrNull { it.first } ?: 0f
        val rowRight = if (rowCount > 0) rowStart(size, ring) + (rowCount - 1) * (size + COMPACT_GAP) else 0f
        return EDGE_INSET + max(ringRight, rowRight) + size / 2
    }

    private fun clampY(anchorY: Float, height: Float, halfExtent: Float): Float {
        val lo = MARGIN + halfExtent
        val hi = height - MARGIN - halfExtent
        return if (lo <= hi) anchorY.coerceIn(lo, hi) else height / 2
    }
}
