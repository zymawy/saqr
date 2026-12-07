package app.mycar.data

import app.mycar.cardata.FuelEvent
import app.mycar.cardata.IdleTotals
import app.mycar.cardata.ServiceReminder
import app.mycar.cardata.TripEvent
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Period

fun TripEvent.Stopped.toEntity(distanceKm: Double? = null) = TripEntity(startedAtMs, timestampMs, distanceKm)

fun TripEntity.toTripEvent() = TripEvent.Stopped(startedAtMs, endedAtMs)

fun FuelEvent.toEntity() = FuelFillEntity(timestampMs, levelBeforePct, levelAfterPct, addedLiters)

fun FuelFillEntity.toFuelEvent(): FuelEvent? {
    val before = levelBeforePct ?: return null
    val after = levelAfterPct ?: return null
    return FuelEvent(timestampMs, before, after, addedLiters)
}

fun loggedFuelFill(timestampMs: Long, addedLiters: Double, pricePerLiter: BigDecimal): FuelFillEntity {
    require(timestampMs >= 0) { "Fill timestamp must be nonnegative" }
    require(addedLiters.isFinite() && addedLiters > 0) { "Added liters must be positive and finite" }
    require(pricePerLiter.signum() >= 0) { "Fuel price must be nonnegative" }
    return FuelFillEntity(timestampMs, null, null, addedLiters, pricePerLiterDecimal = pricePerLiter.toPlainString())
}

fun IdleTotals.toEntity(startedAtMs: Long) = IdleSessionEntity(startedAtMs, durationMs, estimatedFuelLiters)

fun IdleSessionEntity.toIdleTotals() = IdleTotals(durationMs, estimatedFuelLiters)

fun ServiceReminder.toEntity(name: String, id: Long = 0) = ServiceItemEntity(
    name = name,
    lastServiceOdometerKm = lastServiceOdometerKm,
    distanceIntervalKm = distanceIntervalKm,
    lastServiceDateIso = lastServiceDate?.toString(),
    dateIntervalIso = dateInterval?.toString(),
    id = id,
)

fun ServiceItemEntity.toReminder() = ServiceReminder(
    lastServiceOdometerKm = lastServiceOdometerKm,
    distanceIntervalKm = distanceIntervalKm,
    lastServiceDate = lastServiceDateIso?.let(LocalDate::parse),
    dateInterval = dateIntervalIso?.let(Period::parse),
)
