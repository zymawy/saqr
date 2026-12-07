package app.mycar.cardata

data class IdleTotals(val durationMs: Long, val estimatedFuelLiters: Double)

/** Estimates fuel from ignition-on stationary time and a caller-supplied burn rate. */
class IdleTracker(
    private val idleBurnLitersPerHour: Double,
    private val idleSpeedThresholdKmh: Double = 1.0,
    private val maxSampleGapMs: Long = 30_000,
) {
    init {
        require(idleBurnLitersPerHour.isFinite() && idleBurnLitersPerHour >= 0) { "Idle burn rate must be nonnegative and finite" }
        require(idleSpeedThresholdKmh.isFinite() && idleSpeedThresholdKmh >= 0) { "Idle speed threshold must be nonnegative and finite" }
        require(maxSampleGapMs > 0) { "Maximum sample gap must be positive" }
    }

    private var previous: CarSample? = null
    private var idleDurationMs = 0L

    /** Attributes a short interval to the state observed at its start and returns cumulative totals. */
    fun update(sample: CarSample): IdleTotals {
        val last = previous
        if (last == null || sample.timestampMs > last.timestampMs) {
            previous = sample
            if (last != null) {
                val elapsedMs = sample.timestampMs - last.timestampMs
                if (elapsedMs <= maxSampleGapMs && isIdle(last)) idleDurationMs += elapsedMs
            }
        }
        return IdleTotals(idleDurationMs, (idleDurationMs / MILLIS_PER_HOUR) * idleBurnLitersPerHour)
    }

    private fun isIdle(sample: CarSample): Boolean {
        if (sample.ignitionOn != true) return false
        val speed = sample.speedMagnitudeKmh
        return if (speed != null) speed <= idleSpeedThresholdKmh else sample.gear == Gear.PARK
    }
}
