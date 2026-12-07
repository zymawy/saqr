package app.mycar.ui

import app.mycar.ui.menu.ClusterLayout
import app.mycar.ui.menu.IdleFade
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When the collapsed launcher button is faint and when it is solid. */
class IdleFadeTest {
    private val fade = IdleFade(delayMs = 3000, lastTouchMs = 10_000)

    @Test
    fun `the button fades once the wait has passed without a touch, not before`() {
        assertFalse(fade.fadedAt(10_000))
        assertFalse(fade.fadedAt(12_999))
        assertTrue(fade.fadedAt(13_000))
        assertTrue(fade.fadedAt(60_000))
        assertEquals(3000L, fade.waitFrom(10_000))
        assertEquals(1L, fade.waitFrom(12_999))
        assertEquals(0L, fade.waitFrom(50_000))
    }

    @Test
    fun `a touch makes a faint button solid at once and starts the wait over`() {
        assertTrue(fade.fadedAt(20_000))
        val touched = fade.touched(20_000)
        assertFalse(touched.fadedAt(20_000))
        assertFalse(touched.fadedAt(22_999))
        assertTrue(touched.fadedAt(23_000))
        // Touches during the wait keep pushing the fade back.
        assertFalse(touched.touched(22_000).fadedAt(24_999))
    }

    @Test
    fun `the open cluster's button never fades, and closing starts the wait over`() {
        val open = fade.opened(true, 11_000)
        assertFalse(open.fadedAt(11_000))
        assertFalse(open.fadedAt(999_000))
        assertEquals(null, open.waitFrom(999_000))
        val closed = open.opened(false, 40_000)
        assertFalse(closed.fadedAt(42_999))
        assertTrue(closed.fadedAt(43_000))
    }

    @Test
    fun `defaults are 3 seconds and 35 percent, and saved values are kept to what is offered`() {
        assertEquals(3, IdleFade.DEFAULT_SECONDS)
        assertEquals(35, IdleFade.DEFAULT_OPACITY)
        assertEquals(listOf(2, 3, 5, 10), IdleFade.SECONDS_CHOICES)
        assertEquals(listOf(2, 3, 5, 10, 10), listOf(0, 3, 6, 9, 600).map(IdleFade::seconds))
        assertEquals(listOf(20, 20, 35, 100, 100), listOf(-5, 0, 35, 100, 250).map(IdleFade::opacity))
        // The faint button is drawn smaller but stays a full-size touch target.
        assertTrue(ClusterLayout.CENTER_SIZE * IdleFade.IDLE_SCALE >= 64f * ClusterLayout.DP)
    }
}
