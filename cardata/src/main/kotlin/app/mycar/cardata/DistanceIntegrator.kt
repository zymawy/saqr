package app.mycar.cardata

/** Accumulates distance for one stream, using the odometer first and speed over short gaps. */
class DistanceIntegrator(private val maxSampleGapMs: Long = 30_000) {
    init {
        require(maxSampleGapMs > 0) { "Maximum sample gap must be positive" }
    }

    private var previous: CarSample? = null

    var totalKm: Double = 0.0
        private set

    /** Returns the distance added by this sample. */
    fun update(sample: CarSample): Double {
        val last = previous
        if (last != null && sample.timestampMs <= last.timestampMs) return 0.0
        previous = sample
        if (last == null) return 0.0

        val previousOdometer = last.odometerKm
        val currentOdometer = sample.odometerKm
        val distance = if (previousOdometer != null && currentOdometer != null &&
            currentOdometer >= previousOdometer
        ) {
            currentOdometer - previousOdometer
        } else {
            distanceFromSpeed(last, sample)
        }
        totalKm += distance
        return distance
    }

    private fun distanceFromSpeed(from: CarSample, to: CarSample): Double {
        val elapsedMs = to.timestampMs - from.timestampMs
        if (elapsedMs > maxSampleGapMs) return 0.0
        val fromSpeed = from.speedMagnitudeKmh ?: return 0.0
        val toSpeed = to.speedMagnitudeKmh ?: return 0.0
        val averageSpeed = fromSpeed / 2 + toSpeed / 2
        return averageSpeed * (elapsedMs / MILLIS_PER_HOUR)
    }
}
