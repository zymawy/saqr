package app.mycar.ui

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.mycar.core.ClosePolicy
import app.mycar.ui.data.FakeScreenController
import app.mycar.ui.data.Screens
import app.mycar.ui.data.fakeApp
import app.mycar.ui.data.fakeDeps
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
import kotlin.test.assertTrue

/** Closing apps from Saqr: the Running apps sheet and the Cabin cards, with and without the shell helper. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w2560dp-h1440dp-land-mdpi")
class RunningAppsTest {
    @get:Rule(order = 0)
    val hostActivity = object : TestWatcher() {
        override fun starting(description: Description) {
            val app = RuntimeEnvironment.getApplication()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private val nav = Nav()

    private fun start(helper: Boolean): FakeScreenController {
        val screens = FakeScreenController(canBringToMain = helper)
        rule.setContent { SaqrApp(fakeDeps(screens = screens), nav) }
        return screens
    }

    @Test
    fun `running apps closes one app, keeps MicroG greyed, and close all asks first`() {
        val screens = start(helper = true)
        screens.moveApp(fakeApp("vlc").id, Screens.REAR)
        rule.onNodeWithText("Running apps").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Closing it signs Google Maps out", substring = true).assertExists()
        rule.onNodeWithContentDescription("Close " + ClosePolicy.MICROG).assertDoesNotExist()

        // The Cabin card has a Close for the same app; the sheet is drawn after it.
        rule.onAllNodesWithContentDescription("Close VLC").onLast().performClick()
        rule.waitUntil(5000) { screens.state.value.screenOf(fakeApp("vlc").id) == null }
        assertEquals(Screens.DRIVER_STRIP, screens.state.value.screenOf(fakeApp("maps").id))

        screens.moveApp(fakeApp("files").id, Screens.ROOF)
        rule.waitForIdle()
        rule.onNodeWithText("Close all").performClick()
        rule.waitForIdle()
        // Nothing closes until the question is answered.
        rule.onNodeWithText("Close all running apps? (2)").assertExists()
        assertEquals(2, screens.state.value.appOn.size)
        rule.onNodeWithText("Yes, close all").performClick()
        rule.waitUntil(5000) { screens.state.value.appOn.isEmpty() }
    }

    @Test
    fun `without the shell helper the list still shows and says why nothing closes`() {
        val screens = start(helper = false)
        rule.onNodeWithText("Running apps").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Turn on Shizuku to fully close").assertExists()
        rule.onAllNodesWithContentDescription("Close Organic Maps").onLast().assertIsNotEnabled()
        assertTrue(rule.onAllNodesWithText("Close all").fetchSemanticsNodes().isEmpty())
        assertEquals(1, screens.state.value.appOn.size)
    }

    @Test
    fun `a cabin card closes the app on its screen`() {
        val screens = start(helper = true)
        // The fakes start with Organic Maps on the driver strip.
        rule.onAllNodesWithText("Close").onLast().performClick()
        rule.waitUntil(5000) { screens.state.value.appOn.isEmpty() }
        assertEquals(3, rule.onAllNodesWithText("Idle").fetchSemanticsNodes().size)
    }
}
