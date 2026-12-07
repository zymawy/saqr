package app.mycar.ui

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import app.mycar.ui.components.McIcon
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.InstallState
import app.mycar.ui.data.Screens
import app.mycar.ui.data.ShowMethod
import app.mycar.ui.data.SystemToggle
import app.mycar.ui.data.fakeApp
import app.mycar.ui.data.fakeDeps
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.tr
import app.mycar.ui.menu.ButtonFace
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Composes the real screens over the fakes on Robolectric, at the head unit's 2560x1440. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w2560dp-h1440dp-land-mdpi")
class ScreensTest {
    /** Registers the plain host activity the Compose rule launches, so no test-only manifest ships in any variant. */
    @get:Rule(order = 0)
    val hostActivity = object : TestWatcher() {
        override fun starting(description: Description) {
            val app = RuntimeEnvironment.getApplication()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private val deps: AppDeps = fakeDeps()
    private val nav = Nav()

    private fun start() = rule.setContent { SaqrApp(deps, nav) }

    @Test
    fun `every icon path parses`() {
        McIcon.entries.forEach { assertTrue(it.vector.root.size > 0, it.name) }
    }

    @Test
    fun `every tab and dashboard tab composes in English and Arabic`() {
        start()
        for (lang in Lang.entries) {
            deps.settings.update { it.copy(lang = lang) }
            val marks = mapOf(
                Route.HOME to "Favourites", Route.MOVER to "Front of the car", Route.SOUND to "Scenes",
                Route.APPS to "Installed apps", Route.SETTINGS to "System toggles",
            )
            marks.forEach { (route, mark) ->
                nav.go(route)
                rule.waitForIdle()
                assertTrue(rule.onAllNodesWithText(tr(mark, lang), substring = true).fetchSemanticsNodes().isNotEmpty(), "$route $lang")
            }
            val tabs = mapOf(
                DashTab.TODAY to "Driving style", DashTab.TRIPS to "Export CSV", DashTab.FUEL to "Log a fill-up", DashTab.COST to "Cost summary",
                DashTab.HEALTH to "Warning history", DashTab.SERVICE to "Add reminder", DashTab.OFFROAD to "Rear differential lock",
            )
            nav.go(Route.DASH)
            tabs.forEach { (tab, mark) ->
                nav.dashTab = tab
                rule.waitForIdle()
                assertTrue(rule.onAllNodesWithText(tr(mark, lang), substring = true).fetchSemanticsNodes().isNotEmpty(), "$tab $lang")
            }
        }
    }

    @Test
    fun `a system toggle turns on only after the confirm dialog`() {
        start()
        nav.go(Route.SETTINGS)
        assertTrue(deps.settings.settings.value.toggles.isEmpty())
        rule.onNodeWithContentDescription("ADAS voice mute").performScrollTo().assertIsOff().performClick()
        rule.onNodeWithText("Turn on ADAS voice mute?").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        assertTrue(deps.settings.settings.value.toggles.isEmpty())
        rule.onNodeWithContentDescription("ADAS voice mute").performClick()
        rule.onNodeWithText("Turn on").performClick()
        rule.waitForIdle()
        assertEquals(setOf(SystemToggle.ADAS_MUTE), deps.settings.settings.value.toggles)
        rule.onNodeWithContentDescription("ADAS voice mute").assertIsOn()
    }

    @Test
    fun `sound controls are disabled with the reason`() {
        start()
        nav.go(Route.SOUND)
        rule.onNodeWithText("The car does not let apps choose speakers per screen (no audio zones).").assertExists()
        val before = deps.sound.state.value
        rule.onAllNodesWithText("All")[0].performClick()
        assertEquals(before, deps.sound.state.value)
    }

    @Test
    fun `the notification way back cannot be switched off in settings`() {
        start()
        nav.go(Route.SETTINGS)
        rule.onNodeWithContentDescription("Notification").performScrollTo().performClick()
        assertTrue(ShowMethod.NOTIFICATION in deps.button.state.value.showWith)
        rule.onNodeWithContentDescription("Edge swipe").performScrollTo().performClick()
        assertFalse(ShowMethod.EDGE_SWIPE in deps.button.state.value.showWith)
    }

    @Test
    fun `send to screen moves the app in front and says so when there is none`() {
        start()
        nav.sheetOpen = true
        rule.onNodeWithText("Two-finger swipe: Gesture not supported by this car.").assertExists()
        rule.onAllNodesWithText("Roof").onLast().performClick()
        rule.onNodeWithText("There is no app to send from the main display.").assertExists()
        deps.screens.moveApp(fakeApp("vlc").id, Screens.MAIN)
        nav.sheetOpen = true
        rule.onAllNodesWithText("Roof").onLast().performClick()
        rule.waitForIdle()
        assertEquals(fakeApp("vlc").id, deps.screens.state.value.appOn[Screens.ROOF])
    }

    @Test
    fun `an install stops at the fingerprint and waits for the user`() {
        start()
        nav.go(Route.APPS)
        rule.onNodeWithText("Install from URL").performClick()
        rule.onNodeWithContentDescription("URL").performTextReplacement("https://example.org/weather.apk")
        rule.onNodeWithText("Download").performClick()
        rule.mainClock.advanceTimeBy(3000)
        rule.onNodeWithText("SHA-256 fingerprint").assertExists()
        rule.onNodeWithText("9f2c41d0 7a6be5c3 118e0a4d 7f35b29c 6e80d1f4 a7b3c95e 2d6f081a 4c7b3e59").assertExists()
        assertFalse(deps.apps.apps.value.first { it.id == fakeApp("weather").id }.installed)
        rule.onNodeWithText("Install").performClick()
        rule.mainClock.advanceTimeBy(3000)
        rule.waitForIdle()
        assertTrue(deps.apps.apps.value.first { it.id == fakeApp("weather").id }.installed)
        assertEquals(InstallState.Idle, deps.installer.state.value)
    }

    @Test
    fun `cancelling a fetch returns to idle and installs nothing`() {
        start()
        nav.go(Route.APPS)
        rule.onNodeWithText("Send from phone").performClick()
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithText("http://192.168.43.1:8484/u/4f2a9c").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.mainClock.advanceTimeBy(3000)
        assertEquals(InstallState.Idle, deps.installer.state.value)
        assertEquals(3, deps.apps.apps.value.count { !it.installed })
    }

    @Test
    fun `uninstall asks first and also unpins the app`() {
        start()
        nav.go(Route.APPS)
        // Uninstall is behind "more", never the nearest button.
        rule.onNodeWithContentDescription("Uninstall Kids TV").assertDoesNotExist()
        rule.onNodeWithContentDescription("More for Kids TV").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Uninstall Kids TV").performClick()
        rule.onNodeWithText("Uninstall Kids TV?").assertExists()
        assertTrue(deps.apps.apps.value.first { it.id == fakeApp("kids").id }.installed)
        rule.onAllNodesWithText("Uninstall").filterToOne(hasClickAction() and !hasContentDescription("Uninstall", substring = true)).performClick()
        rule.waitForIdle()
        assertFalse(deps.apps.apps.value.first { it.id == fakeApp("kids").id }.installed)
        assertFalse(fakeApp("kids").component in deps.settings.settings.value.pins.ordered)
    }

    @Test
    fun `home shows the top tabs, favourites, recents without pinned apps, and no missing readings`() {
        start()
        rule.onNodeWithText("Move screens").assertExists()
        rule.onNodeWithContentDescription("Organic Maps").assertExists()
        // VLC and Files were in front recently and are not pinned; Maps was too, but it is already a favourite.
        rule.onNodeWithContentDescription("VLC").assertExists()
        rule.onNodeWithContentDescription("Files").assertExists()
        assertEquals(1, rule.onAllNodesWithContentDescription("Organic Maps").fetchSemanticsNodes().size)
        rule.onNodeWithContentDescription("Saqr menu").assertDoesNotExist()
        assertTrue(rule.onAllNodesWithText("--", substring = true).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText("Kids scene").assertExists()
    }

    @Test
    fun `cabin cards move apps - send one to a screen from the picker, bring it back, and never mirror`() {
        start()
        rule.onNodeWithContentDescription("Swipe from the edge to open all apps").assertDoesNotExist()
        // The fakes start with Maps on the driver strip and nothing on Rear or Roof. Cards: Rear, Roof, Driver strip.
        assertEquals(2, rule.onAllNodesWithText("Idle").fetchSemanticsNodes().size)
        assertEquals(3, rule.onAllNodesWithText("Send an app here").fetchSemanticsNodes().size)
        // An empty screen offers only "Send an app here".
        assertEquals(1, rule.onAllNodesWithText("Bring back to Main").fetchSemanticsNodes().size)
        assertTrue(rule.onAllNodesWithText("Mirror", substring = true).fetchSemanticsNodes().isEmpty())

        rule.onAllNodesWithText("Send an app here")[0].performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Send an app to Rear").assertExists()
        rule.onNodeWithText("Without Shizuku the app starts again on that screen and loses its place.").assertExists()
        rule.onNodeWithContentDescription("Send VLC").performClick()
        rule.waitUntil(5000) { deps.screens.state.value.appOn[Screens.REAR] == fakeApp("vlc").id }
        rule.waitForIdle()
        assertEquals(2, rule.onAllNodesWithText("Bring back to Main").fetchSemanticsNodes().size)

        rule.onAllNodesWithText("Bring back to Main")[0].performClick()
        rule.waitUntil(5000) { deps.screens.state.value.appOn[Screens.MAIN] == fakeApp("vlc").id }
        assertEquals(null, deps.screens.state.value.appOn[Screens.REAR])
        assertTrue(deps.screens.state.value.mirrored.isEmpty())
    }

    @Test
    fun `mirroring is a labelled copy on the mover page and a sheet from the launcher, off until chosen`() {
        start()
        assertTrue(deps.screens.state.value.mirrored.isEmpty())
        nav.go(Route.MOVER)
        rule.onNodeWithText("Show a copy of Main on...").assertExists()
        nav.openMirror()
        rule.waitForIdle()
        rule.onNodeWithText("Mirror Main to").assertExists()
        rule.onAllNodesWithContentDescription("Copy Main to Roof").onLast().assertIsOff().performClick()
        rule.waitForIdle()
        assertEquals(setOf(Screens.ROOF), deps.screens.state.value.mirrored)
        rule.onAllNodesWithContentDescription("Copy Main to Roof").onLast().assertIsOn()
    }

    @Test
    fun `settings show where each two-finger swipe sends the app and whether it works`() {
        start()
        nav.go(Route.SETTINGS)
        rule.onNodeWithText("Gestures").performScrollTo().assertExists()
        rule.onNodeWithText("Gesture not supported by this car.").assertExists()
        for (label in listOf("Swipe up", "Swipe down", "Swipe left", "Swipe right", "Back to Main")) rule.onNodeWithText(label).assertExists()
    }

    @Test
    fun `opening an app that is on another screen asks, and without a shell helper it cannot be brought over`() {
        start()
        // The fakes start with Organic Maps on the driver strip.
        rule.onNodeWithContentDescription("Organic Maps").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Organic Maps is on Driver strip").assertExists()
        rule.onNodeWithText("To use it here, close it on that screen first.").assertExists()
        rule.onNodeWithText("Bring it here").assertIsNotEnabled()
        assertEquals(Route.HOME, nav.route)
        rule.onNodeWithText("Open there").performClick()
        rule.waitForIdle()
        assertEquals(Screens.DRIVER_STRIP, deps.screens.state.value.screenOf(fakeApp("maps").id))
        rule.onNodeWithText("Organic Maps is on Driver strip").assertDoesNotExist()
        // An app that is nowhere else opens straight away.
        rule.onNodeWithContentDescription("Anghami").performClick()
        rule.waitForIdle()
        assertEquals(Screens.MAIN, deps.screens.state.value.screenOf(fakeApp("anghami").id))
    }

    @Test
    fun `hiding the button asks first and says how to get it back, and home offers the way back`() {
        start()
        nav.go(Route.SETTINGS)
        rule.onNodeWithText("Hide button").performScrollTo().performClick()
        rule.waitForIdle()
        // Nothing is hidden by the first tap: a sheet asks, and names every way back.
        assertFalse(deps.button.state.value.hidden)
        rule.onNodeWithText("Hide the Saqr button?").assertExists()
        rule.onNodeWithText("Show, in the Saqr notification").assertExists()
        rule.onNodeWithText("A double tap in this corner of the screen: Top left").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        assertFalse(deps.button.state.value.hidden)
        rule.onNodeWithText("Hide the Saqr button?").assertDoesNotExist()

        rule.onNodeWithText("Hide button").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("Hide button").onLast().performClick()
        rule.waitForIdle()
        assertTrue(deps.button.state.value.hidden)

        nav.home()
        rule.waitForIdle()
        rule.onNodeWithText("The Saqr button is hidden.").assertExists()
        rule.onNodeWithText("Show the Saqr button").performClick()
        rule.waitForIdle()
        assertFalse(deps.button.state.value.hidden)
        rule.onNodeWithText("The Saqr button is hidden.").assertDoesNotExist()
    }

    @Test
    fun `the fade delay is chosen in settings and starts at 3 seconds and 35 percent`() {
        start()
        nav.go(Route.SETTINGS)
        assertEquals(3, deps.button.state.value.idleFadeSeconds)
        assertEquals(35, deps.button.state.value.idleOpacity)
        rule.onNodeWithText("Fade after").performScrollTo().assertExists()
        rule.onNodeWithText("Idle opacity").assertExists()
        rule.onNodeWithText("10 s").performClick()
        rule.waitForIdle()
        assertEquals(10, deps.button.state.value.idleFadeSeconds)
    }

    @Test
    fun `apps page - tapping a row or Open opens the app, Move to offers the screens`() {
        start()
        nav.go(Route.APPS)
        rule.onNodeWithText("VLC").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(Screens.MAIN, deps.screens.state.value.screenOf(fakeApp("vlc").id))
        assertEquals(fakeApp("vlc").id, nav.openApp)

        nav.go(Route.APPS)
        rule.onNodeWithContentDescription("Open Files").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(fakeApp("files").id, nav.openApp)

        // Maps is on the driver strip: opening it asks instead of starting it twice.
        nav.go(Route.APPS)
        rule.onNodeWithContentDescription("Open Organic Maps").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Organic Maps is on Driver strip").assertExists()
        nav.elsewhereApp = null

        rule.onNodeWithContentDescription("Move to... Quran Android").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(nav.sheetOpen)
        rule.onAllNodesWithText("Roof").onLast().performClick()
        rule.waitUntil(5000) { deps.screens.state.value.appOn[Screens.ROOF] == fakeApp("quran").id }
    }

    @Test
    fun `a long press on a favourite offers the other screens for that app`() {
        start()
        rule.onNodeWithContentDescription("Kids TV").performTouchInput { longClick() }
        rule.waitForIdle()
        assertTrue(nav.sheetOpen)
        rule.onAllNodesWithText("Roof").onLast().performClick()
        rule.waitForIdle()
        assertEquals(fakeApp("kids").id, deps.screens.state.value.appOn[Screens.ROOF])
    }

    @Test
    fun `the button image falls back to choosing a photo and keeps the chosen face`() {
        start()
        nav.go(Route.SETTINGS)
        assertEquals(ButtonFace.SAQR, deps.button.state.value.face)
        rule.onNodeWithText("Saqr mark").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(ButtonFace.SAQR, deps.button.state.value.face)
    }

    @Test
    fun `searching the app grid filters by name`() {
        start()
        // Home lists app names of its own, so the grid is opened over a page that has none.
        nav.go(Route.DASH)
        nav.openGrid()
        rule.onNodeWithContentDescription("Search apps").performTextInput("quran")
        rule.onNodeWithText("Quran Android").assertExists()
        rule.onNodeWithText("VLC").assertDoesNotExist()
    }

    @Test
    fun `logging a fill-up adds it to the list`() {
        start()
        nav.go(Route.DASH)
        nav.dashTab = DashTab.FUEL
        val before = deps.car.snapshot.value.fills.size
        rule.onNodeWithText("Log a fill-up").performClick()
        rule.onNodeWithContentDescription("Liters").performTextInput("53.3")
        rule.onNodeWithText("Save fill-up").performClick()
        rule.waitForIdle()
        assertEquals(before + 1, deps.car.snapshot.value.fills.size)
        assertEquals(53.3, deps.car.snapshot.value.fills.first().liters)
    }
}
