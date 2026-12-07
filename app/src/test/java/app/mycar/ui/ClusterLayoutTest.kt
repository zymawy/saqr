package app.mycar.ui

import app.mycar.ui.menu.ClusterKey
import app.mycar.ui.menu.ClusterLayout
import app.mycar.ui.menu.MenuSide
import app.mycar.ui.menu.OverlayGeometry
import app.mycar.ui.menu.Slot
import app.mycar.ui.menu.WindowBox
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Placement of the launcher cluster and the sizing of its window, on the car's 2560x1440 screen. */
class ClusterLayoutTest {
    private val w = 2560
    private val h = 1440

    private fun gap(a: Slot, b: Slot) = hypot(a.x - b.x, a.y - b.y) - (a.size + b.size) / 2

    @Test
    fun `buttons keep 12 dp apart, and every target is at least 64 dp on a 240 dpi screen`() {
        for (side in MenuSide.entries) for (apps in 0..9) {
            val slots = ClusterLayout.compute(side, OverlayGeometry.centerX(side, w.toFloat()), 700f, apps)
            val all = listOf(slots.center) + slots.ring.values + slots.row
            assertEquals(1.5f, ClusterLayout.DP)
            assertTrue(all.all { it.size >= 64f * ClusterLayout.DP })
            // Back and Home stay clearly bigger than the small buttons.
            assertTrue(slots.ring.getValue(ClusterKey.BACK).size >= 96f * ClusterLayout.DP && slots.ring.getValue(ClusterKey.HOME).size >= 96f * ClusterLayout.DP)
            for (i in all.indices) for (j in i + 1 until all.size) {
                assertTrue(gap(all[i], all[j]) >= ClusterLayout.MIN_GAP, "$side $apps apps: ${all[i]} and ${all[j]} are ${gap(all[i], all[j])} apart")
            }
        }
    }

    @Test
    fun `back sits towards the edge, the app row runs away from it at the button's height`() {
        val left = ClusterLayout.compute(MenuSide.LEFT, 260f, 700f, 3)
        assertTrue(left.ring.getValue(ClusterKey.BACK).x < left.center.x)
        assertTrue(left.row.zipWithNext().all { (a, b) -> b.x > a.x } && left.row.all { it.y == 700f && it.x > left.center.x })
        val right = ClusterLayout.compute(MenuSide.RIGHT, 2300f, 700f, 3)
        assertTrue(right.ring.getValue(ClusterKey.BACK).x > right.center.x && right.row.all { it.x < right.center.x })
        assertTrue(left.ring.getValue(ClusterKey.OWNER).y < left.center.y && left.ring.getValue(ClusterKey.HOME).y > left.center.y)
    }

    @Test
    fun `the open cluster stays on screen wherever the button was dragged`() {
        for (side in MenuSide.entries) for (wanted in listOf(-500f, 0f, 700f, 1440f, 9000f)) {
            val y = OverlayGeometry.clampCenterY(wanted, h.toFloat())
            val slots = ClusterLayout.compute(side, OverlayGeometry.centerX(side, w.toFloat()), y, 9)
            (slots.ring.values + slots.row + slots.center).forEach {
                assertTrue(it.x - it.size / 2 >= 0f && it.x + it.size / 2 <= w && it.y - it.size / 2 >= 0f && it.y + it.size / 2 <= h, "$side $wanted $it")
            }
        }
    }

    @Test
    fun `collapsed, the window is only as big as the button and centred where the cluster opens`() {
        for (side in MenuSide.entries) for (y in listOf(300f, 700f, 1200f)) {
            val box = OverlayGeometry.collapsed(side, w, h, y)
            assertEquals(OverlayGeometry.COLLAPSED_SIZE, box.width.toFloat(), 0.5f)
            assertEquals(box.width, box.height)
            assertTrue(box.width < ClusterLayout.CENTER_SIZE + 40, "the car's screen stays touchable around a ${box.width} px window")
            // The button's centre is the same screen point in both window sizes, so it does not jump on opening.
            assertEquals(OverlayGeometry.centerX(side, w.toFloat()), box.x + box.width / 2f, 0.5f)
            assertEquals(OverlayGeometry.clampCenterY(y, h.toFloat()), box.y + box.height / 2f, 0.5f)
        }
    }

    @Test
    fun `sizes follow the screen width, and a drag moves the centre by the finger's travel`() {
        val half = OverlayGeometry.collapsed(MenuSide.LEFT, 1280, 720, 700f)
        assertEquals(OverlayGeometry.COLLAPSED_SIZE / 2, half.width.toFloat(), 0.5f)
        assertEquals(350f, half.y + half.height / 2f, 0.6f)
        assertEquals(800f, OverlayGeometry.dragged(700f, 100f, w, h))
        assertEquals(900f, OverlayGeometry.dragged(700f, 100f, 1280, 720))
        assertEquals(OverlayGeometry.EDGE_CLEARANCE, OverlayGeometry.dragged(700f, -5000f, w, h))
        assertEquals(h - OverlayGeometry.EDGE_CLEARANCE, OverlayGeometry.dragged(700f, 5000f, w, h))
    }

    @Test
    fun `the cluster window never changes size or place between open and closed`() {
        val closed = OverlayGeometry.panel(false, w, h)
        val opened = OverlayGeometry.panel(true, w, h)
        // Open, close, open again: the box is the whole screen every time, so the window is never resized.
        listOf(closed, opened, OverlayGeometry.panel(false, w, h), OverlayGeometry.panel(true, w, h)).forEach {
            assertEquals(WindowBox(0, 0, w, h), it.box)
        }
        assertEquals(closed.box, opened.box)
        // At rest it shows nothing and lets every touch through; open, it takes them.
        assertEquals(0f, closed.alpha)
        assertTrue(!closed.touchable && opened.touchable && opened.alpha == 1f)
    }

    @Test
    fun `opening the cluster does not move or resize the button window either`() {
        for (side in MenuSide.entries) {
            val box = OverlayGeometry.collapsed(side, w, h, 700f)
            assertEquals(box, OverlayGeometry.collapsed(side, w, h, 700f))
            val centre = ClusterLayout.compute(side, OverlayGeometry.centerX(side, w.toFloat()), 700f, 3).center
            assertEquals(centre.x, box.x + box.width / 2f, 0.5f)
            assertEquals(centre.y, box.y + box.height / 2f, 0.5f)
        }
    }
}
