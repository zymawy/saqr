package app.mycar.cardata

data class DrivingStyleConfig(
    val harshAccelerationMps2: Double = 3.0,
    val harshBrakingMps2: Double = 3.0,
    val maxSampleGapMs: Long = 5_000,
) {
    init {
        require(harshAccelerationMps2.isFinite() && harshAccelerationMps2 > 0) { "Harsh acceleration threshold must be positive and finite" }
        require(harshBrakingMps2.isFinite() && harshBrakingMps2 > 0) { "Harsh braking threshold must be positive and finite" }
        require(maxSampleGapMs > 0) { "Maximum sample gap must be positive" }
    }
}

data class DrivingCounts(val harshAccelerationCount: Int, val harshBrakingCount: Int)

/** Counts one event per continuous stretch that meets a harsh acceleration or braking threshold. */
class DrivingStyle(private val config: DrivingStyleConfig = DrivingStyleConfig()) {
    private enum class Pace { ACCELERATING_HARD, BRAKING_HARD, OTHER }

    private var previous: CarSample? = null
    private var lastPace = Pace.OTHER
    private var counts = DrivingCounts(0, 0)

    fun update(sample: CarSample): DrivingCounts {
        val last = previous
        if (last != null && sample.timestampMs <= last.timestampMs) return counts
        previous = sample
        if (last == null) return counts

        val pace = paceBetween(last, sample)
        if (pace != lastPace) {
            counts = when (pace) {
                Pace.ACCELERATING_HARD -> counts.copy(harshAccelerationCount = counts.harshAccelerationCount + 1)
                Pace.BRAKING_HARD -> counts.copy(harshBrakingCount = counts.harshBrakingCount + 1)
                Pace.OTHER -> counts
            }
        }
        lastPace = pace
        return counts
    }

    private fun paceBetween(from: CarSample, to: CarSample): Pace {
        val elapsedMs = to.timestampMs - from.timestampMs
        if (elapsedMs > config.maxSampleGapMs) return Pace.OTHER
        val fromSpeed = from.speedMagnitudeKmh ?: return Pace.OTHER
        val toSpeed = to.speedMagnitudeKmh ?: return Pace.OTHER
        val acceleration = ((toSpeed - fromSpeed) / 3.6) / (elapsedMs / 1_000.0)
        return when {
            acceleration >= config.harshAccelerationMps2 -> Pace.ACCELERATING_HARD
            acceleration <= -config.harshBrakingMps2 -> Pace.BRAKING_HARD
            else -> Pace.OTHER
        }
    }
}
