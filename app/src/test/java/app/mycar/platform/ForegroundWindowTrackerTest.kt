package app.mycar.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ForegroundWindowTrackerTest {
    @Test
    fun `secondary and unknown displays never replace the main foreground`() {
        val tracker = ForegroundWindowTracker("app.mycar")
        tracker.windowChanged(0, "app.example.player", "app.example.player.Activity")

        tracker.windowChanged(4, "app.example.maps", "app.example.maps.Activity")
        tracker.windowChanged(-1, "app.example.browser", "app.example.browser.Activity")

        assertEquals(ForegroundWindow("app.example.player", "app.example.player.Activity"), tracker.current)
    }

    @Test
    fun `main system windows or Saqr clear the old app rather than sending it`() {
        val tracker = ForegroundWindowTracker("app.mycar")
        for (packageName in listOf("com.autolink", "com.autolink.launcher", "com.android.systemui", "app.mycar", null)) {
            tracker.windowChanged(0, "app.example.player", "app.example.player.Activity")

            tracker.windowChanged(0, packageName, null)

            assertNull(tracker.current)
        }
    }

    @Test
    fun `recent apps are newest first, each once, without system windows or other displays`() {
        val tracker = ForegroundWindowTracker("app.mycar")
        for (name in listOf("app.a", "app.b", "com.android.systemui", "app.a", "app.mycar", "com.autolink.launcher", "app.c")) {
            tracker.windowChanged(0, name, null)
        }
        tracker.windowChanged(4, "app.rear", null)

        assertEquals(listOf("app.c", "app.a", "app.b"), tracker.recent)
    }

    @Test
    fun `each other display remembers its own app until a system window takes it`() {
        val tracker = ForegroundWindowTracker("app.mycar")
        tracker.windowChanged(4, "app.rear", null)
        tracker.windowChanged(5, "app.roof", null)
        tracker.windowChanged(0, "app.main", null)
        assertEquals(mapOf(4 to "app.rear", 5 to "app.roof"), tracker.onOtherDisplays)

        tracker.windowChanged(4, "com.android.systemui", null)
        tracker.windowChanged(-1, "app.nowhere", null)

        assertEquals(mapOf(5 to "app.roof"), tracker.onOtherDisplays)
        assertEquals("app.main", tracker.current?.packageName)
    }
}
