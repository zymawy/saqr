package app.mycar.core

object LongBarRegions {
    const val displayId = 2
    const val width = 4032
    const val height = 284
    /**
     * Density of the middle-strip virtual display. Matches MAIN (240), not the bar (213): apps such as Google Maps
     * do not declare configChanges=density, so a 240->213 move relaunched them and dropped the active route.
     */
    const val densityDpi = 240
    const val middleW = 1170
    const val minStart = 1300
    const val minWidth = height
    const val widgetStart = 1500
    const val widgetEnd = 3450
    const val widgetWidth = widgetEnd - widgetStart
    const val rightX = 3602
    const val virtualDisplayName = "Saqr MiddleStrip"

    val rightW: Int get() = width - rightX
    val default = LongBarRegion(LongBarAlignment.RIGHT, middleW)

    fun supportsDisplay(widthPx: Int, heightPx: Int): Boolean = widthPx == width && heightPx == height

    fun clamp(alignment: LongBarAlignment, regionWidth: Int): LongBarRegion =
        LongBarRegion(alignment, regionWidth.coerceIn(minWidth, widgetWidth))
}

enum class LongBarAlignment { LEFT, CENTER, RIGHT }

enum class LongBarZoom(val percent: Int) {
    PERCENT_100(100), PERCENT_150(150), PERCENT_200(200);

    fun bufferSize(regionWidth: Int): LongBarBufferSize = LongBarBufferSize(
        (regionWidth * percent + 50) / 100,
        LongBarRegions.height * percent / 100,
    )

    companion object {
        val default = PERCENT_150
        fun fromPercent(percent: Int): LongBarZoom? = entries.firstOrNull { it.percent == percent }
    }
}

data class LongBarBufferSize(val width: Int, val height: Int)

data class LongBarLayout(val region: LongBarRegion, val zoom: LongBarZoom) {
    val bufferSize: LongBarBufferSize get() = zoom.bufferSize(region.width)
}

data class LongBarRegion(val alignment: LongBarAlignment, val width: Int) {
    init {
        require(width in LongBarRegions.minWidth..LongBarRegions.widgetWidth)
    }

    val start: Int get() = when (alignment) {
        LongBarAlignment.LEFT -> LongBarRegions.widgetStart
        LongBarAlignment.CENTER -> LongBarRegions.widgetStart + (LongBarRegions.widgetWidth - width) / 2
        LongBarAlignment.RIGHT -> LongBarRegions.widgetEnd - width
    }

    val end: Int get() = start + width

    fun matchesWindow(x: Int, y: Int, widthPx: Int, heightPx: Int): Boolean =
        x >= LongBarRegions.minStart && x == start && y == 0 && widthPx == width && heightPx == LongBarRegions.height
}
