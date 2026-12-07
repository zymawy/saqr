package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TwoFingerSwipeDetectorTest {
    @Test
    fun `parallel movements report all four directions on the first lift`() {
        val deltas = mapOf(
            SwipeDirection.UP to (0.0 to -90.0),
            SwipeDirection.DOWN to (0.0 to 90.0),
            SwipeDirection.LEFT to (-90.0 to 0.0),
            SwipeDirection.RIGHT to (90.0 to 0.0),
        )

        for ((direction, delta) in deltas) {
            val detector = startSwipe()
            val end = listOf(origin(7).move(delta), origin(3).move(delta))

            assertNull(detector.update(SwipeSample(150, SwipePhase.MOVE, end)))
            assertEquals(direction, detector.update(SwipeSample(200, SwipePhase.POINTER_UP, end)))
            assertNull(detector.update(SwipeSample(201, SwipePhase.UP, end.take(1))))
        }
    }

    @Test
    fun `pinching and unequal two-finger drag do not trigger`() {
        val ends = listOf(
            listOf(origin(3).move(-90.0 to 0.0), origin(7).move(90.0 to 0.0)),
            listOf(origin(3).move(70.0 to 0.0), origin(7).move(140.0 to 0.0)),
        )

        for (end in ends) {
            assertNull(startSwipe().update(SwipeSample(200, SwipePhase.POINTER_UP, end)))
        }
    }

    @Test
    fun `one-finger scrolling does not trigger`() {
        val detector = TwoFingerSwipeDetector()
        val single = listOf(origin(3))
        val scrolled = single.map { it.move(0.0 to 130.0) }

        val results = listOf(
            SwipeSample(0, SwipePhase.DOWN, single),
            SwipeSample(100, SwipePhase.MOVE, scrolled),
            SwipeSample(110, SwipePhase.UP, scrolled),
        ).map(detector::update)

        assertEquals(listOf(null, null, null), results)
    }

    @Test
    fun `the configurable distance and duration bounds reject short or slow drags`() {
        val config = TwoFingerSwipeConfig(minDistanceDp = 80.0, maxDurationMs = 120)
        val end = origins().map { it.move(80.0 to 0.0) }

        assertEquals(SwipeDirection.RIGHT, startSwipe(config).update(SwipeSample(130, SwipePhase.POINTER_UP, end)))
        assertNull(startSwipe(config).update(SwipeSample(131, SwipePhase.POINTER_UP, end)))
        assertNull(startSwipe(config).update(SwipeSample(100, SwipePhase.POINTER_UP, origins().map { it.move(79.0 to 0.0) })))
    }

    @Test
    fun `relaxed swipes recorded on the G700 main screen are accepted with the default config`() {
        // Recorded 2026-12-07 with getevent on the car: 1335 ms, both fingers about 654 dp down.
        val slow = listOf(origin(3).move(54.0 to 653.3), origin(7).move(10.0 to 655.3))
        assertEquals(SwipeDirection.DOWN, startSwipe().update(SwipeSample(10 + 1335, SwipePhase.POINTER_UP, slow)))

        // 574 ms, fingers drifted 53 dp apart over a 540-580 dp swipe.
        val drifting = listOf(origin(3).move(-6.0 to 580.7), origin(7).move(-41.3 to 540.7))
        assertEquals(SwipeDirection.DOWN, startSwipe().update(SwipeSample(10 + 574, SwipePhase.POINTER_UP, drifting)))
    }

    @Test
    fun `diagonal movement has no dominant axis`() {
        val detector = startSwipe()
        val end = origins().map { it.move(90.0 to -90.0) }

        assertNull(detector.update(SwipeSample(150, SwipePhase.POINTER_UP, end)))
    }

    @Test
    fun `cancellation or a third finger invalidates the active pair`() {
        val invalidations = listOf(
            SwipeSample(50, SwipePhase.CANCEL, emptyList()),
            SwipeSample(50, SwipePhase.POINTER_DOWN, origins() + SwipePointer(8, 140.0, 100.0)),
        )
        val end = SwipeSample(140, SwipePhase.POINTER_UP, origins().map { it.move(100.0 to 0.0) })

        for (invalidation in invalidations) {
            val detector = startSwipe()
            detector.update(invalidation)

            assertNull(detector.update(end))
        }
    }

    private fun startSwipe(config: TwoFingerSwipeConfig = TwoFingerSwipeConfig()) = TwoFingerSwipeDetector(config).apply {
        update(SwipeSample(0, SwipePhase.DOWN, listOf(origin(3))))
        update(SwipeSample(10, SwipePhase.POINTER_DOWN, origins()))
    }

    private fun origins() = listOf(origin(3), origin(7))

    private fun origin(id: Int) = SwipePointer(id, if (id == 3) 40.0 else 100.0, 120.0)

    private fun SwipePointer.move(delta: Pair<Double, Double>) = copy(xDp = xDp + delta.first, yDp = yDp + delta.second)
}
