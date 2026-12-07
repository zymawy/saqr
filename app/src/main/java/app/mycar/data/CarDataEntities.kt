package app.mycar.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    val startedAtMs: Long,
    val endedAtMs: Long,
    val distanceKm: Double? = null,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

@Entity(tableName = "fuel_fills")
data class FuelFillEntity(
    val timestampMs: Long,
    val levelBeforePct: Double?,
    val levelAfterPct: Double?,
    val addedLiters: Double,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pricePerLiterDecimal: String? = null,
)

@Entity(tableName = "idle_sessions")
data class IdleSessionEntity(
    val startedAtMs: Long,
    val durationMs: Long,
    val estimatedFuelLiters: Double,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

@Entity(tableName = "service_items")
data class ServiceItemEntity(
    val name: String,
    val lastServiceOdometerKm: Double?,
    val distanceIntervalKm: Double?,
    val lastServiceDateIso: String?,
    val dateIntervalIso: String?,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)
