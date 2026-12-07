package app.mycar.cardata

import kotlin.math.abs

private const val MOVING_LEVEL_WINDOW = 3

data class FuelEventConfig(
    val minimumIncreasePct: Double = 5.0,
    val noiseTolerancePct: Double = 1.0,
    val confirmationSamples: Int = 2,
    val stationarySpeedKmh: Double = 1.0,
) {
    init {
        require(minimumIncreasePct > 0 && minimumIncreasePct <= 100) { "Minimum fuel increase must be positive and at most 100%" }
        require(noiseTolerancePct >= 0 && noiseTolerancePct < minimumIncreasePct) { "Noise tolerance must be below the minimum fuel increase" }
        require(confirmationSamples >= 2) { "Fuel level changes need at least two readings" }
        require(stationarySpeedKmh.isFinite() && stationarySpeedKmh >= 0) { "Stationary speed must be nonnegative and finite" }
    }
}

data class FuelEvent(
    val timestampMs: Long,
    val levelBeforePct: Double,
    val levelAfterPct: Double,
    val addedLiters: Double,
)

/** Estimates a fill-up from a sustained level increase while the vehicle is stationary or speed is unavailable. */
class FuelEventDetector(private val config: FuelEventConfig = FuelEventConfig()) {
    private enum class Change { INCREASE, DECREASE }

    private data class Candidate(
        val change: Change,
        val timestampMs: Long,
        val firstLevelPct: Double,
        val samples: Int = 1,
    )

    private var lastTimestampMs = -1L
    private var tankCapacityLiters: Double? = null
    private var baselinePct: Double? = null
    private val movingLevels = ArrayDeque<Double>(MOVING_LEVEL_WINDOW)
    private var candidate: Candidate? = null

    fun update(sample: CarSample): FuelEvent? {
        if (sample.timestampMs <= lastTimestampMs) return null
        lastTimestampMs = sample.timestampMs

        if (tankCapacityLiters != sample.fuelLitersCapacity) {
            tankCapacityLiters = sample.fuelLitersCapacity
            baselinePct = null
            movingLevels.clear()
            candidate = null
        }

        val level = sample.fuelLevelPct
        val moving = (sample.speedMagnitudeKmh ?: 0.0) > config.stationarySpeedKmh
        if (moving) {
            if (level != null) updateMovingBaseline(level)
            candidate = null
            return null
        }
        movingLevels.clear()
        if (level == null) {
            candidate = null
            return null
        }
        val baseline = baselinePct
        if (baseline == null) {
            baselinePct = level
            return null
        }

        val difference = level - baseline
        val change = when {
            difference >= config.minimumIncreasePct -> Change.INCREASE
            difference < -config.noiseTolerancePct -> Change.DECREASE
            else -> {
                candidate = null
                return null
            }
        }

        val pending = candidate
        val confirmed = if (pending != null && pending.change == change &&
            abs(pending.firstLevelPct - level) <= config.noiseTolerancePct
        ) {
            pending.copy(samples = pending.samples + 1)
        } else {
            Candidate(change, sample.timestampMs, level)
        }
        if (confirmed.samples < config.confirmationSamples) {
            candidate = confirmed
            return null
        }

        baselinePct = level
        candidate = null
        return when (change) {
            Change.INCREASE -> FuelEvent(
                timestampMs = confirmed.timestampMs,
                levelBeforePct = baseline,
                levelAfterPct = level,
                addedLiters = (difference / 100.0) * sample.fuelLitersCapacity,
            )
            Change.DECREASE -> null
        }
    }

    private fun updateMovingBaseline(level: Double) {
        if (movingLevels.isEmpty()) baselinePct?.let(movingLevels::addLast)
        if (movingLevels.size == MOVING_LEVEL_WINDOW) movingLevels.removeFirst()
        movingLevels.addLast(level)

        // The median follows sustained changes and rejects a single high or low slosh reading.
        if (movingLevels.size == MOVING_LEVEL_WINDOW) {
            baselinePct = movingLevels.sorted()[MOVING_LEVEL_WINDOW / 2]
        }
    }
}
