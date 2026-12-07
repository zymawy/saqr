package app.mycar.wiring

import android.app.Application
import app.mycar.core.WheelAction
import app.mycar.platform.WheelButtonControls
import app.mycar.platform.WheelLearning
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class WheelSettingsTest {
    @Test
    fun defaultsAllCodesToNoneAndKeepsEachBindingAfterRestart() {
        val context = RuntimeEnvironment.getApplication()
        val settings = PrefsSettingsStore(context)
        assertTrue(settings.settings.value.wheelActions.isEmpty())
        val selected = mapOf(502 to WheelAction.NEXT, 503 to WheelAction.SHOW_CAR_INFO)
        settings.update { it.copy(wheelActions = selected) }
        assertEquals(selected, PrefsSettingsStore(context).settings.value.wheelActions)
        settings.update { it.copy(wheelActions = selected + (502 to WheelAction.NONE)) }
        assertEquals(mapOf(503 to WheelAction.SHOW_CAR_INFO), PrefsSettingsStore(context).settings.value.wheelActions)
    }

    @Test
    fun onlyAWaitingLearningSessionConsumesThePress() {
        val available = MutableStateFlow(false)
        val controls = WheelButtonControls(available)
        controls.learn()
        assertFalse(controls.learnPress(503))
        available.value = true
        controls.learn()
        assertTrue(controls.learnPress(503))
        assertEquals(WheelLearning.Learned(503), controls.learning.value)
        assertFalse(controls.learnPress(503))
        controls.learn()
        controls.stopLearning()
        assertFalse(controls.learnPress(504))
    }
}
