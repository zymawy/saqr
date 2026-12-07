package app.mycar.ui

import app.mycar.ui.menu.MenuLayout
import app.mycar.ui.menu.MenuSide
import app.mycar.ui.menu.MenuStyle
import app.mycar.ui.menu.RadialLayout
import app.mycar.ui.menu.Slot
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RadialLayoutTest {
    private val width = 2560f
    private val height = 1440f

    /** Clear space between two round targets. */
    private fun gap(a: Slot, b: Slot) = hypot(a.x - b.x, a.y - b.y) - (a.size + b.size) / 2

    private fun everyLayout(check: (String, MenuStyle, MenuLayout) -> Unit) {
        for (style in MenuStyle.entries) for (side in MenuSide.entries) for (size in listOf(80f, 96f, 112f)) {
            for (system in 3..5) for (pins in 4..8) for (anchor in listOf(0f, 700f, height)) {
                val layout = RadialLayout.compute(style, side, width, height, anchor, system, pins, hasSend = true, wantedSize = size)
                check("$style $side size=$size system=$system pins=$pins anchor=$anchor", style, layout)
            }
        }
    }

    @Test
    fun `every target is at least 64`() = everyLayout { case, _, layout ->
        (layout.items + layout.center).forEach { assertTrue(it.size >= RadialLayout.MIN_TARGET, "$case: ${it.size}") }
    }

    @Test
    fun `no targets overlap and gaps hold`() = everyLayout { case, style, layout ->
        val minGap = if (style == MenuStyle.COMPACT) 12f else 16f
        val all = layout.items + layout.center
        for (i in all.indices) for (j in i + 1 until all.size) {
            val clear = gap(all[i], all[j])
            assertTrue(clear >= minGap - 0.01f, "$case: slots $i and $j are $clear apart")
        }
    }

    @Test
    fun `everything stays on screen`() = everyLayout { case, _, layout ->
        (layout.items + layout.center).forEach { slot ->
            assertTrue(slot.x - slot.size / 2 >= 0f && slot.x + slot.size / 2 <= width, "$case: x ${slot.x}")
            assertTrue(slot.y - slot.size / 2 >= 0f && slot.y + slot.size / 2 <= height, "$case: y ${slot.y}")
        }
    }

    @Test
    fun `slot counts match the items asked for`() = everyLayout { case, _, layout ->
        assertTrue(layout.system.size in 3..5 && layout.pins.size in 4..8 && layout.send != null, case)
    }

    @Test
    fun `right side mirrors the left side`() {
        for (style in MenuStyle.entries) {
            val left = RadialLayout.compute(style, MenuSide.LEFT, width, height, 700f, 4, 6, true, 96f)
            val right = RadialLayout.compute(style, MenuSide.RIGHT, width, height, 700f, 4, 6, true, 96f)
            left.items.zip(right.items).forEach { (l, r) ->
                assertEquals(width - l.x, r.x, 0.01f)
                assertEquals(l.y, r.y, 0.01f)
            }
        }
    }

    @Test
    fun `items open away from the screen edge`() = everyLayout { case, _, layout ->
        val left = layout.center.x < width / 2
        layout.items.forEach { assertTrue(if (left) it.x >= layout.center.x - 0.01f else it.x <= layout.center.x + 0.01f, case) }
    }

    @Test
    fun `compact pins sit in one row level with the button`() {
        val layout = RadialLayout.compute(MenuStyle.COMPACT, MenuSide.LEFT, width, height, 700f, 4, 8, true, 96f)
        (layout.pins + listOfNotNull(layout.send)).forEach { assertEquals(layout.center.y, it.y, 0.01f) }
        assertEquals(layout.pins.map { it.x }.sorted(), layout.pins.map { it.x })
    }

    @Test
    fun `labeled items stack in one evenly spaced column`() {
        val layout = RadialLayout.compute(MenuStyle.LABELED, MenuSide.LEFT, width, height, 700f, 3, 5, true, 96f)
        val steps = layout.items.zipWithNext { a, b -> b.y - a.y }
        steps.forEach { assertEquals(96f + RadialLayout.LABELED_GAP, it, 0.01f) }
    }

    @Test
    fun `compact shrinks icons before leaving a narrow screen`() {
        val layout = RadialLayout.compute(MenuStyle.COMPACT, MenuSide.LEFT, 1200f, 480f, 240f, 4, 8, true, 112f)
        assertTrue(layout.items.all { it.size < 112f && it.size >= RadialLayout.MIN_TARGET })
    }
}
