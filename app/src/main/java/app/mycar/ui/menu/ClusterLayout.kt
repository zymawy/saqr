package app.mycar.ui.menu

import app.mycar.core.MediaAction

/** The fixed buttons of the launcher cluster. */
enum class ClusterKey(val mediaAction: MediaAction? = null) {
    BRIGHTNESS, SEND, BACK, CLOSE, HOME, TRAY, OWNER, MIRROR, HIDE, CAR_INFO,
    MEDIA_PREVIOUS(MediaAction.PREVIOUS), MEDIA_PLAY_PAUSE(MediaAction.PLAY_PAUSE), MEDIA_NEXT(MediaAction.NEXT),
}

data class ClusterSlots(val center: Slot, val ring: Map<ClusterKey, Slot>, val row: List<Slot>)

/**
 * Placement of the floating launcher's cluster, free of Compose so it runs in plain unit tests.
 * A centre button, a tight ring of glass buttons around it, the owner mark above, and a row of
 * app bubbles running away from the screen edge. Design units, y down.
 */
object ClusterLayout {
    /**
     * Design units per dp. The canvas is the car screen's own pixels (2560 wide) and that screen is
     * 240 dpi, so one dp is 1.5 units. Touch sizes below are set in dp and converted once, here.
     */
    const val DP = 1.5f
    const val CENTER_SIZE = 110f * DP
    const val LARGE = 96f * DP

    /** The smallest button: 64 dp, the minimum touch target. */
    const val SMALL = 64f * DP
    const val OWNER = 88f * DP
    const val BUBBLE = 100f * DP
    const val MIN_GAP = 12f * DP
    private const val ROW_GAP = 14f * DP
    private const val ROW_START = 120f * DP

    private fun at(x: Float, y: Float, size: Float) = Slot(x * DP, y * DP, size)

    /** Offsets from the centre (in dp) for a launcher on the left edge: x grows away from the edge. */
    private val RING: Map<ClusterKey, Slot> = mapOf(
        ClusterKey.BACK to at(-115f, 0f, LARGE),
        ClusterKey.HOME to at(0f, 115f, LARGE),
        ClusterKey.BRIGHTNESS to at(-90.5f, -90.5f, SMALL),
        ClusterKey.SEND to at(61.6f, -78.8f, SMALL),
        ClusterKey.CLOSE to at(-90.5f, 90.5f, SMALL),
        ClusterKey.TRAY to at(90.5f, 90.5f, SMALL),
        ClusterKey.OWNER to at(6f, -152f, OWNER),
        // Second tier, out of the way: mirroring is a deliberate choice, never the nearest button.
        ClusterKey.MIRROR to at(-80f, -175f, SMALL),
        // Opposite Mirror, also out of the way: hiding the button asks first, and is never a slip of the finger.
        ClusterKey.HIDE to at(-80f, 175f, SMALL),
        ClusterKey.CAR_INFO to at(95f, -164f, SMALL),
        ClusterKey.MEDIA_PREVIOUS to at(181f, -116f, SMALL),
        ClusterKey.MEDIA_PLAY_PAUSE to at(257f, -116f, SMALL),
        ClusterKey.MEDIA_NEXT to at(333f, -116f, SMALL),
    )

    /** How far the open cluster reaches from the centre: towards the edge, up and down. */
    val REACH_EDGE: Float = RING.values.maxOf { -it.x + it.size / 2 }
    val REACH_UP: Float = RING.values.maxOf { -it.y + it.size / 2 }
    val REACH_DOWN: Float = RING.values.maxOf { it.y + it.size / 2 }

    /** Centre of the button from its screen edge: just far enough in for the ring to open without moving it. */
    val CENTER_INSET: Float = REACH_EDGE + 16f

    /** [centerX] and [centerY] are where the centre button sits in the host. */
    fun compute(side: MenuSide, centerX: Float, centerY: Float, appCount: Int): ClusterSlots {
        val away = if (side == MenuSide.LEFT) 1f else -1f
        fun place(offset: Slot) = Slot(centerX + away * offset.x, centerY + offset.y, offset.size)
        return ClusterSlots(
            center = Slot(centerX, centerY, CENTER_SIZE),
            ring = RING.mapValues { place(it.value) },
            row = (0 until appCount).map { i -> place(Slot(ROW_START + i * (BUBBLE + ROW_GAP), 0f, BUBBLE)) },
        )
    }
}
