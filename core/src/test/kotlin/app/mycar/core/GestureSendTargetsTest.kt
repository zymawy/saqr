package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals

class GestureSendTargetsTest {
    @Test
    fun `defaults map up to the driver strip, down to the roof, left to the rear and right back to main`() {
        val targets = GestureSendTargets()

        assertEquals(listOf(2, 5, 4, 0), SwipeDirection.entries.map { targets.screenFor(it).value })
    }

    @Test
    fun `every direction can be remapped`() {
        val targets = GestureSendTargets(up = ScreenId(5), down = ScreenId(2), left = ScreenId(0), right = ScreenId(4))

        assertEquals(listOf(5, 2, 0, 4), SwipeDirection.entries.map { targets.screenFor(it).value })
    }
}
