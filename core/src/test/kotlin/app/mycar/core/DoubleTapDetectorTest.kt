package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DoubleTapDetectorTest {
    @Test
    fun `single taps and taps outside the window never trigger`() {
        val detector = DoubleTapDetector(timeoutMs = 300)

        val results = listOf(100L, 401L, 1_000L).map(detector::tap)

        assertEquals(listOf(false, false, false), results)
    }

    @Test
    fun `the timeout edge is accepted and a triple tap triggers once`() {
        val detector = DoubleTapDetector(timeoutMs = 120)

        val results = listOf(1_000L, 1_120L, 1_200L).map(detector::tap)

        assertEquals(listOf(false, true, false), results)
    }

    @Test
    fun `duplicate and late taps cannot complete a pair`() {
        val detector = DoubleTapDetector(timeoutMs = 250)

        assertFalse(detector.tap(500))
        assertFalse(detector.tap(500))
        assertFalse(detector.tap(499))
        assertTrue(detector.tap(750))
    }

    @Test
    fun `timeout must be positive`() {
        assertFailsWith<IllegalArgumentException> { DoubleTapDetector(timeoutMs = 0) }
    }
}
