package app.mycar.core

import kotlin.math.abs
import kotlin.math.hypot

enum class SwipeDirection { UP, DOWN, LEFT, RIGHT }

enum class SwipePhase { DOWN, POINTER_DOWN, MOVE, POINTER_UP, UP, CANCEL }

data class SwipePointer(val id: Int, val xDp: Double, val yDp: Double)

data class SwipeSample(val timeMs: Long, val phase: SwipePhase, val pointers: List<SwipePointer>)

data class TwoFingerSwipeConfig(
    val minDistanceDp: Double = 64.0,
    // Measured on the G700 main screen: relaxed two-finger swipes take 0.4-1.4 s.
    val maxDurationMs: Long = 1500,
    val minAxisRatio: Double = 1.5,
    val maxPointerDivergenceDp: Double = 40.0,
    // Fingers drift apart on long swipes; allow this share of the shorter finger's travel when it exceeds the floor above.
    val maxPointerDivergenceRatio: Double = 0.15,
) {
    init {
        require(minDistanceDp.isFinite() && minDistanceDp > 0)
        require(maxDurationMs > 0)
        require(minAxisRatio.isFinite() && minAxisRatio > 1)
        require(maxPointerDivergenceDp.isFinite() && maxPointerDivergenceDp >= 0)
        require(maxPointerDivergenceRatio.isFinite() && maxPointerDivergenceRatio >= 0)
    }
}

class TwoFingerSwipeDetector(private val config: TwoFingerSwipeConfig = TwoFingerSwipeConfig()) {
    private var awaitingSecondPointer = false
    private var start: SwipeSample? = null

    /** Include the lifting pointer in the POINTER_UP sample. Coordinates use screen dp. */
    fun update(sample: SwipeSample): SwipeDirection? = when (sample.phase) {
        SwipePhase.DOWN -> {
            start = null
            awaitingSecondPointer = sample.pointers.size == 1
            null
        }
        SwipePhase.POINTER_DOWN -> {
            start = if (awaitingSecondPointer && sample.pointers.hasTwoDistinctIds()) {
                sample.copy(pointers = sample.pointers.toList())
            } else {
                null
            }
            awaitingSecondPointer = false
            null
        }
        SwipePhase.MOVE -> {
            if (start?.let { !samePointers(it, sample) } == true) start = null
            null
        }
        SwipePhase.POINTER_UP -> {
            val from = start
            reset()
            from?.let { classify(it, sample) }
        }
        SwipePhase.UP, SwipePhase.CANCEL -> {
            reset()
            null
        }
    }

    private fun reset() {
        start = null
        awaitingSecondPointer = false
    }

    private fun classify(from: SwipeSample, to: SwipeSample): SwipeDirection? {
        if (from.timeMs < 0 || to.timeMs <= from.timeMs || to.timeMs - from.timeMs > config.maxDurationMs) return null
        if (!samePointers(from, to)) return null

        val first = movement(from.pointers[0], to)
        val second = movement(from.pointers[1], to)
        val direction = first.direction() ?: return null
        if (direction != second.direction()) return null
        val travel = minOf(hypot(first.x, first.y), hypot(second.x, second.y))
        val allowed = maxOf(config.maxPointerDivergenceDp, travel * config.maxPointerDivergenceRatio)
        return direction.takeIf {
            hypot(first.x - second.x, first.y - second.y) <= allowed
        }
    }

    private fun samePointers(from: SwipeSample, to: SwipeSample): Boolean =
        to.pointers.hasTwoDistinctIds() && from.pointers.all { pointer -> to.pointers.any { it.id == pointer.id } }

    private fun List<SwipePointer>.hasTwoDistinctIds(): Boolean = size == 2 && this[0].id != this[1].id

    private fun movement(origin: SwipePointer, end: SwipeSample): Movement {
        val destination = end.pointers.first { it.id == origin.id }
        return Movement(destination.xDp - origin.xDp, destination.yDp - origin.yDp)
    }

    private data class Movement(val x: Double, val y: Double)

    private fun Movement.direction(): SwipeDirection? {
        if (!x.isFinite() || !y.isFinite()) return null
        val horizontal = abs(x)
        val vertical = abs(y)
        return when {
            horizontal >= config.minDistanceDp && horizontal >= vertical * config.minAxisRatio ->
                if (x > 0) SwipeDirection.RIGHT else SwipeDirection.LEFT
            vertical >= config.minDistanceDp && vertical >= horizontal * config.minAxisRatio ->
                if (y > 0) SwipeDirection.DOWN else SwipeDirection.UP
            else -> null
        }
    }
}
