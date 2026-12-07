package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LongBarTest {
    @Test
    fun defaultIsRightAlignedAndLeavesTheDrivingAreaAndDateUncovered() {
        val region = LongBarRegions.default
        assertEquals(2280, region.start)
        assertEquals(1170, region.width)
        assertEquals(3450, region.end)
        assertEquals(430, LongBarRegions.rightW)
        assertTrue(region.matchesWindow(2280, 0, 1170, 284))
        assertFalse(region.matchesWindow(0, 0, 4032, 284))
        assertFalse(region.matchesWindow(2279, 0, 1170, 284))
        assertFalse(region.matchesWindow(2280, 1, 1170, 284))
    }

    @Test
    fun alignmentAndWidthStayInsideWidgetRow() {
        assertEquals(1500, LongBarRegion(LongBarAlignment.LEFT, 1170).start)
        assertEquals(1890, LongBarRegion(LongBarAlignment.CENTER, 1170).start)
        for (alignment in LongBarAlignment.entries) {
            val widest = LongBarRegions.clamp(alignment, Int.MAX_VALUE)
            val narrowest = LongBarRegions.clamp(alignment, Int.MIN_VALUE)
            assertEquals(1500, widest.start)
            assertEquals(3450, widest.end)
            assertEquals(284, narrowest.width)
            assertTrue(narrowest.start >= 1500)
            assertTrue(narrowest.end <= 3450)
        }
        assertTrue(LongBarRegions.supportsDisplay(4032, 284))
        assertFalse(LongBarRegions.supportsDisplay(2560, 1440))
    }

    @Test
    fun zoomScalesTheBufferWithoutChangingThePhysicalWindow() {
        val region = LongBarRegions.default
        val expectedSizes = listOf(LongBarBufferSize(1170, 284), LongBarBufferSize(1755, 426), LongBarBufferSize(2340, 568))
        val layouts = LongBarZoom.entries.map { LongBarLayout(region, it) }
        assertEquals(expectedSizes, layouts.map { it.bufferSize })
        for (layout in layouts) {
            assertTrue(layout.region.matchesWindow(2280, 0, 1170, 284))
            assertEquals(3450, layout.region.end)
        }
        assertEquals(240, LongBarRegions.densityDpi)
    }

    @Test
    fun defaultZoomRoundsFractionalBufferPixelsAndContainsTheLargestChoice() {
        val region = LongBarRegion(LongBarAlignment.LEFT, 1171)
        assertEquals(150, LongBarZoom.default.percent)
        assertEquals(LongBarBufferSize(1757, 426), LongBarLayout(region, LongBarZoom.default).bufferSize)
        assertEquals(LongBarBufferSize(3900, 568), LongBarZoom.PERCENT_200.bufferSize(LongBarRegions.widgetWidth))
        assertNull(LongBarZoom.fromPercent(125))
    }

    @Test
    fun widgetsRemainVisibleByDefaultDuringAnAppSession() {
        val strip = MiddleStripState()
        assertNull(strip.observe(null, needsWidgetFallback = false, nowMs = 0))
        assertNull(strip.observe("example.maps", needsWidgetFallback = false, nowMs = 10))
        assertEquals("example.maps", strip.packageName)
        assertNull(strip.observe(null, needsWidgetFallback = false, nowMs = 40_000))
        assertNull(strip.packageName)
    }

    @Test
    fun fallbackReassertsAfterThirtySecondsAndRestoresOnToggleOrEmpty() {
        val strip = MiddleStripState()
        val broadcasts = mutableListOf<Int>()
        fun update(pkg: String?, needsFallback: Boolean, time: Long) {
            strip.observe(pkg, needsFallback, time)?.let { broadcasts += it.status }
        }
        update("example.maps", true, 100)
        update("example.maps", true, 30_099)
        update("example.maps", true, 30_100)
        update("example.maps", false, 30_200)
        update("example.maps", true, 30_300)
        update(null, true, 30_400)
        update(null, true, 30_500)
        assertEquals(listOf(2, 2, 0, 2, 0), broadcasts)
    }

    @Test
    fun fallbackRequiresBothVisibleWindowsOnDisplayTwo() {
        fun window(index: Int, title: String, display: Int, visible: Boolean = true) = """
            Window #$index Window{abcd u0 $title}:
              mDisplayId=$display rootTaskId=400 mSession=Session{123}
              mViewVisibility=0x${if (visible) 0 else 8}
              mHasSurface=true isReadyForDisplay()=$visible
        """.trimIndent()
        val above = window(1, "Saqr MiddleStrip", 2)
        val below = window(3, "Saqr MiddleStrip", 2)
        val instrument = window(2, "com.autolink.instrument/.Presentation", 2)
        assertEquals(InstrumentWindowOrder.ABOVE, InstrumentWindowOrder.read("$above\n$instrument"))
        assertEquals(InstrumentWindowOrder.BELOW, InstrumentWindowOrder.read("$instrument\n$below"))
        assertEquals(InstrumentWindowOrder.UNKNOWN, InstrumentWindowOrder.read("$above\n" +
            window(0, "com.autolink.instrument/.Presentation", 0)))
        assertEquals(InstrumentWindowOrder.UNKNOWN, InstrumentWindowOrder.read("$above\n" +
            window(0, "com.autolink.instrument/.Presentation", 2, visible = false)))
    }
}
