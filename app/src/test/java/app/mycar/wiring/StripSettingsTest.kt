package app.mycar.wiring

import android.app.Application
import app.mycar.core.LongBarAlignment
import app.mycar.core.LongBarRegions
import app.mycar.core.LongBarZoom
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class StripSettingsTest {
    @Test
    fun uses1170ByDefaultAndRestoresAUserSelected1208AfterRestart() {
        val context = RuntimeEnvironment.getApplication()
        val first = PrefsSettingsStore(context)
        assertEquals(1170, first.settings.value.longBar.width)
        assertEquals(2280, first.settings.value.longBar.start)
        first.update { it.copy(longBar = LongBarRegions.clamp(LongBarAlignment.RIGHT, 1208)) }

        val restored = PrefsSettingsStore(context).settings.value.longBar
        assertEquals(1208, restored.width)
        assertEquals(2242, restored.start)
        assertEquals(3450, restored.end)
    }

    @Test
    fun defaultsTo150PercentAndPersistsZoomWithoutChangingTheRegion() {
        val context = RuntimeEnvironment.getApplication()
        val store = PrefsSettingsStore(context)
        val region = store.settings.value.longBar
        assertEquals(LongBarZoom.PERCENT_150, store.settings.value.longBarZoom)

        LongBarZoom.entries.forEach { choice ->
            store.update { it.copy(longBarZoom = choice) }
            val restored = PrefsSettingsStore(context).settings.value
            assertEquals(choice, restored.longBarZoom)
            assertEquals(region, restored.longBar)
        }
    }
}
