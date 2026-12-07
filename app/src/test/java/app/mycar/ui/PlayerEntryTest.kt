package app.mycar.ui

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1706dp-h960dp-land-hdpi")
class PlayerEntryTest {
    @get:Rule(order = 0)
    val hostActivity = object : TestWatcher() {
        override fun starting(description: Description) {
            val app = RuntimeEnvironment.getApplication()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun `Home opens the player and the player rejects a cleartext link`() {
        val deps = fakeDeps()
        compose.setContent { SaqrApp(deps) }
        compose.onNodeWithText("Saqr Player").assertIsDisplayed().performClick()
        compose.onNodeWithText("Play test stream").assertIsDisplayed()
        compose.onNodeWithContentDescription("HTTPS video link").performTextInput("http://example.com/test.mp4")
        compose.onNodeWithText("Play link").performClick()
        compose.onNodeWithText("Enter a direct HTTPS link to an HLS, DASH or MP4 video.").assertIsDisplayed()
        compose.onNodeWithText("Home").performClick()
        compose.onNodeWithText("Play test stream").assertDoesNotExist()
    }
}
