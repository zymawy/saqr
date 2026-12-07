package app.mycar.cardata

internal fun sample(
    timestampMs: Long,
    speedKmh: Double? = null,
    fuelLevelPct: Double? = null,
    odometerKm: Double? = null,
    gear: Gear? = null,
    ignitionOn: Boolean? = null,
) = CarSample(
    timestampMs = timestampMs,
    speedKmh = speedKmh,
    fuelLevelPct = fuelLevelPct,
    fuelLitersCapacity = 60.0,
    odometerKm = odometerKm,
    gear = gear,
    ignitionOn = ignitionOn,
)
