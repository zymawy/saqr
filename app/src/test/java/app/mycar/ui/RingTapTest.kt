package app.mycar.ui

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import app.mycar.ui.components.McIcon
import app.mycar.ui.menu.ClusterApp
import app.mycar.ui.menu.ClusterItem
import app.mycar.ui.menu.ClusterKey
import app.mycar.ui.menu.ClusterLayout
import app.mycar.ui.menu.ClusterMenu
import app.mycar.ui.menu.MenuSide
import app.mycar.ui.menu.OverlayGeometry
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/** Taps the centre of every launcher button and checks that exactly that button answers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w2560dp-h1440dp-land-mdpi")
class RingTapTest {
    @get:Rule(order = 0)
    val hostActivity = object : TestWatcher() {
        override fun starting(description: Description) {
            val app = RuntimeEnvironment.getApplication()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private val ring = ClusterKey.entries.map { ClusterItem(it, it.name, McIcon.HOME) }
    private val tapped = mutableListOf<String>()
    private var open by mutableStateOf(false)

    private fun apps(count: Int) = (0 until count).map { ClusterApp("app$it", "app $it", McIcon.GRID, Color.Gray, null) }

    private fun start(apps: List<ClusterApp>, side: MenuSide) = rule.setContent {
        ClusterMenu(
            open, { open = !open }, OverlayGeometry.centerX(side, 2560f), 700f, side, ring, apps,
            onItem = { tapped += it.name }, onApp = { tapped += it }, onAppLongPress = { tapped += "long:$it" }, centerLabel = "menu",
            centerFace = {},
        )
    }

    private fun tap(x: Float, y: Float) = rule.onRoot().performTouchInput { click(Offset(x, y)) }

    private fun everyCentre(appCount: Int, side: MenuSide) {
        val apps = apps(appCount)
        start(apps, side)
        val slots = ClusterLayout.compute(side, OverlayGeometry.centerX(side, 2560f), 700f, appCount)
        open = true
        rule.waitForIdle()
        ring.forEach { item ->
            tapped.clear()
            val slot = slots.ring.getValue(item.key)
            tap(slot.x, slot.y)
            rule.waitForIdle()
            assertEquals(listOf(item.key.name), tapped, "$side, $appCount apps")
        }
        apps.forEachIndexed { i, app ->
            tapped.clear()
            tap(slots.row[i].x, slots.row[i].y)
            rule.waitForIdle()
            assertEquals(listOf(app.key), tapped, "$side, $appCount apps")
        }
    }

    @Test
    fun `no apps, each button centre hits its own action`() = everyCentre(0, MenuSide.LEFT)

    @Test
    fun `three apps on the left`() = everyCentre(3, MenuSide.LEFT)

    @Test
    fun `nine apps on the right`() = everyCentre(9, MenuSide.RIGHT)

    @Test
    fun `a long press on an app is told apart from a tap`() {
        start(apps(2), MenuSide.LEFT)
        val slots = ClusterLayout.compute(MenuSide.LEFT, OverlayGeometry.centerX(MenuSide.LEFT, 2560f), 700f, 2)
        open = true
        rule.waitForIdle()
        rule.onRoot().performTouchInput { longClick(Offset(slots.row[1].x, slots.row[1].y)) }
        rule.waitForIdle()
        assertEquals(listOf("long:app1"), tapped)
    }

    @Test
    fun `one tap on the centre opens the cluster and it stays open`() {
        start(apps(2), MenuSide.LEFT)
        val centre = ClusterLayout.compute(MenuSide.LEFT, OverlayGeometry.centerX(MenuSide.LEFT, 2560f), 700f, 2).center
        tap(centre.x, centre.y)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(true, open)
        assertEquals(emptyList(), tapped)
    }

    @Test
    fun `a press that began while the cluster was opening does not close it when released later`() {
        start(apps(2), MenuSide.LEFT)
        rule.mainClock.autoAdvance = false
        open = true
        rule.mainClock.advanceTimeBy(48)
        rule.onRoot().performTouchInput { down(Offset(1800f, 300f)) }
        // Released once the cluster has settled, and sooner than a long press: only where it began rules it out.
        rule.mainClock.advanceTimeBy(250)
        rule.onRoot().performTouchInput { up() }
        rule.mainClock.advanceTimeBy(400)
        assertEquals(true, open)
    }

    @Test
    fun `holding the centre button does nothing at all - it never hides and never opens`() {
        start(apps(2), MenuSide.LEFT)
        val centre = ClusterLayout.compute(MenuSide.LEFT, OverlayGeometry.centerX(MenuSide.LEFT, 2560f), 700f, 2).center
        rule.onRoot().performTouchInput { longClick(Offset(centre.x, centre.y), durationMillis = 2000) }
        rule.waitForIdle()
        assertEquals(false, open)
        assertEquals(emptyList(), tapped)
        // Held again while open: still nothing, and it stays open.
        open = true
        rule.waitForIdle()
        rule.onRoot().performTouchInput { longClick(Offset(centre.x, centre.y), durationMillis = 2000) }
        rule.waitForIdle()
        assertEquals(true, open)
        assertEquals(emptyList(), tapped)
    }

    @Test
    fun `the hide button only reports that it was tapped - hiding is for the confirm sheet`() {
        start(apps(0), MenuSide.LEFT)
        val hide = ClusterLayout.compute(MenuSide.LEFT, OverlayGeometry.centerX(MenuSide.LEFT, 2560f), 700f, 0).ring.getValue(ClusterKey.HIDE)
        open = true
        rule.waitForIdle()
        tap(hide.x, hide.y)
        rule.waitForIdle()
        assertEquals(listOf("HIDE"), tapped)
    }

    @Test
    fun `a press in the corner of a button's square does nothing`() {
        start(emptyList(), MenuSide.LEFT)
        val home = ClusterLayout.compute(MenuSide.LEFT, OverlayGeometry.centerX(MenuSide.LEFT, 2560f), 700f, 0).ring.getValue(ClusterKey.HOME)
        open = true
        rule.waitForIdle()
        tap(home.x + home.size * 0.43f, home.y + home.size * 0.43f)
        rule.waitForIdle()
        assertEquals(emptyList(), tapped)
        assertEquals(true, open)
    }

    @Test
    fun `taps while the cluster is opening are ignored, a tap outside closes it afterwards`() {
        start(apps(2), MenuSide.LEFT)
        val slots = ClusterLayout.compute(MenuSide.LEFT, OverlayGeometry.centerX(MenuSide.LEFT, 2560f), 700f, 2)
        rule.mainClock.autoAdvance = false
        open = true
        // Mid-flight: tap where a ring button and an app bubble will land. Each tap itself takes a frame
        // or two of the clock, so only a few fit before the buttons have truly arrived.
        rule.mainClock.advanceTimeBy(16)
        listOf(slots.ring.getValue(ClusterKey.BACK), slots.row.last()).forEach { slot -> tap(slot.x, slot.y) }
        assertEquals(emptyList(), tapped)
        assertEquals(true, open)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        tap(1800f, 300f)
        rule.waitForIdle()
        assertEquals(false, open)
    }
}
