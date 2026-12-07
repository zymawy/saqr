package app.mycar.cardata

data class TripDetectorConfig(
    val stopConfirmationMs: Long = 5_000,
    val movingThresholdKmh: Double = 1.0,
    val startConfirmationMs: Long = 1_000,
    val speedOnlyStopTimeoutMs: Long = 10 * 60_000,
) {
    init {
        require(stopConfirmationMs > 0) { "Stop confirmation time must be positive" }
        require(movingThresholdKmh.isFinite() && movingThresholdKmh >= 0) { "Moving threshold must be nonnegative and finite" }
        require(startConfirmationMs >= 0) { "Start confirmation time must be nonnegative" }
        require(speedOnlyStopTimeoutMs > 0) { "Speed-only stop timeout must be positive" }
    }
}

sealed interface TripEvent {
    val timestampMs: Long

    data class Started(override val timestampMs: Long) : TripEvent

    data class Stopped(val startedAtMs: Long, override val timestampMs: Long) : TripEvent {
        val durationMs: Long get() = timestampMs - startedAtMs
    }
}

/** Emits events from one ordered vehicle stream. Duplicate and late samples are ignored. */
class TripDetector(private val config: TripDetectorConfig = TripDetectorConfig()) {
    private enum class StopEvidence { IGNITION_OR_PARK, SPEED_ONLY }

    private data class StopCandidate(val timestampMs: Long, val evidence: StopEvidence)

    private var lastTimestampMs = -1L
    private var startedAtMs: Long? = null
    private var startCandidateMs: Long? = null
    private var stopCandidate: StopCandidate? = null

    fun update(sample: CarSample): TripEvent? {
        val timestamp = sample.timestampMs
        if (timestamp <= lastTimestampMs) return null
        lastTimestampMs = timestamp

        val speed = sample.speedMagnitudeKmh
        val moving = speed != null && speed > config.movingThresholdKmh
        val startedAt = startedAtMs
        if (startedAt == null) return startTrip(sample, moving)

        val evidence = when {
            moving || sample.ignitionOn == true -> null
            sample.ignitionOn == false || sample.gear == Gear.PARK -> StopEvidence.IGNITION_OR_PARK
            sample.gear == null && speed != null -> StopEvidence.SPEED_ONLY
            else -> null
        }
        if (evidence == null) {
            stopCandidate = null
            return null
        }

        val candidate = stopCandidate?.takeIf { it.evidence == evidence }
            ?: StopCandidate(timestamp, evidence).also { stopCandidate = it }
        val timeout = when (evidence) {
            StopEvidence.IGNITION_OR_PARK -> config.stopConfirmationMs
            StopEvidence.SPEED_ONLY -> config.speedOnlyStopTimeoutMs
        }
        if (timestamp - candidate.timestampMs < timeout) return null

        startedAtMs = null
        stopCandidate = null
        return TripEvent.Stopped(startedAt, candidate.timestampMs)
    }

    private fun startTrip(sample: CarSample, moving: Boolean): TripEvent.Started? {
        val starting = sample.ignitionOn == true || (sample.ignitionOn == null && moving)
        if (!starting) {
            startCandidateMs = null
            return null
        }

        val startedAt = startCandidateMs ?: sample.timestampMs.also { startCandidateMs = it }
        if (!moving && sample.timestampMs - startedAt < config.startConfirmationMs) return null

        startedAtMs = startedAt
        startCandidateMs = null
        return TripEvent.Started(startedAt)
    }
}
