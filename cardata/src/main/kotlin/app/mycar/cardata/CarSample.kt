package app.mycar.cardata

import kotlin.math.abs

enum class Gear {
    PARK,
    REVERSE,
    NEUTRAL,
    DRIVE,
    LOW,
}

/** A timestamped reading from one vehicle. A null field means the reading was unavailable. */
data class CarSample(
    val timestampMs: Long,
    val speedKmh: Double? = null,
    val fuelLevelPct: Double? = null,
    val fuelLitersCapacity: Double,
    val odometerKm: Double? = null,
    val gear: Gear? = null,
    val ignitionOn: Boolean? = null,
    val batteryPct: Double? = null,
) {
    init {
        require(timestampMs >= 0) { "Timestamp must be nonnegative" }
        require(speedKmh == null || speedKmh.isFinite()) { "Speed must be finite" }
        require(fuelLevelPct == null || fuelLevelPct in 0.0..100.0) { "Fuel level must be 0 to 100%" }
        require(fuelLitersCapacity.isFinite() && fuelLitersCapacity > 0) { "Tank capacity must be positive and finite" }
        require(odometerKm == null || (odometerKm.isFinite() && odometerKm >= 0)) { "Odometer must be nonnegative and finite" }
        require(batteryPct == null || batteryPct in 0.0..100.0) { "Battery level must be 0 to 100%" }
    }

    // Some sources report reverse speed as negative.
    internal val speedMagnitudeKmh: Double?
        get() = speedKmh?.let { abs(it) }
}

internal const val MILLIS_PER_HOUR = 3_600_000.0
