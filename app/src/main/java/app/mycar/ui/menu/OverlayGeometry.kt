package app.mycar.ui.menu

import kotlin.math.roundToInt

/** A window rectangle in screen pixels, from the top-left corner of the display. */
data class WindowBox(val x: Int, val y: Int, val width: Int, val height: Int)

/** The cluster window in one of its two states. Only [touchable] and [alpha] ever differ. */
data class PanelSpec(val box: WindowBox, val touchable: Boolean, val alpha: Float)

/**
 * Sizing for the floating launcher's two windows over other apps: one only as big as the button, so the
 * car's own screen stays touchable around it, and one covering the screen for the open cluster.
 * Design units are the same 2560-wide canvas the app uses; [scale] turns them into pixels.
 */
object OverlayGeometry {
    /** Room around the button for its rim and shadow. */
    private const val GLOW = 16f
    const val COLLAPSED_SIZE = ClusterLayout.CENTER_SIZE + 2 * GLOW
    const val DEFAULT_Y_FRACTION = 700f / 1440f

    /**
     * How close to the top or bottom the button's centre may sit. It leaves room for the open cluster,
     * so the button does not jump when the cluster opens around it.
     */
    val EDGE_CLEARANCE: Float = maxOf(ClusterLayout.REACH_UP, ClusterLayout.REACH_DOWN) + 16f

    fun scale(screenWidthPx: Int): Float = screenWidthPx / 2560f

    fun clampCenterY(centerY: Float, screenHeight: Float): Float =
        if (screenHeight >= 2 * EDGE_CLEARANCE) centerY.coerceIn(EDGE_CLEARANCE, screenHeight - EDGE_CLEARANCE) else screenHeight / 2

    /** Centre of the button in the full-screen window, in design units. */
    fun centerX(side: MenuSide, screenWidth: Float): Float =
        if (side == MenuSide.LEFT) ClusterLayout.CENTER_INSET else screenWidth - ClusterLayout.CENTER_INSET

    /** The button-sized window, with the button's centre at [centerY] (design units). */
    fun collapsed(side: MenuSide, screenWidthPx: Int, screenHeightPx: Int, centerY: Float): WindowBox {
        val scale = scale(screenWidthPx)
        val size = (COLLAPSED_SIZE * scale).roundToInt()
        val x = (centerX(side, screenWidthPx / scale) * scale - size / 2f).roundToInt()
        val y = (clampCenterY(centerY, screenHeightPx / scale) * scale - size / 2f).roundToInt()
        return WindowBox(x, y, size, size)
    }

    /**
     * The full-screen window the open cluster is drawn in. It is added once and stays attached at this
     * size for good: resizing a window on every open shows a blank frame. At rest it is see-through
     * and lets every touch pass to the car's own screen.
     */
    fun panel(active: Boolean, screenWidthPx: Int, screenHeightPx: Int): PanelSpec =
        PanelSpec(WindowBox(0, 0, screenWidthPx, screenHeightPx), touchable = active, alpha = if (active) 1f else 0f)

    /** New centre after the finger moved [dragPx] down the screen from where the drag began. */
    fun dragged(startCenterY: Float, dragPx: Float, screenWidthPx: Int, screenHeightPx: Int): Float {
        val scale = scale(screenWidthPx)
        return clampCenterY(startCenterY + dragPx / scale, screenHeightPx / scale)
    }

}
