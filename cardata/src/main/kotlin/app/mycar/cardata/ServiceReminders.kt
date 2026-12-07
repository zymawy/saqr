package app.mycar.cardata

import java.time.LocalDate
import java.time.Period

data class ServiceReminder(
    val lastServiceOdometerKm: Double? = null,
    val distanceIntervalKm: Double? = null,
    val lastServiceDate: LocalDate? = null,
    val dateInterval: Period? = null,
) {
    init {
        require((lastServiceOdometerKm == null) == (distanceIntervalKm == null)) { "Supply both the service odometer and its interval" }
        require((lastServiceDate == null) == (dateInterval == null)) { "Supply both the service date and its interval" }
        require(distanceIntervalKm != null || dateInterval != null) { "At least one service interval is required" }
        if (lastServiceOdometerKm != null && distanceIntervalKm != null) {
            require(lastServiceOdometerKm.isFinite() && lastServiceOdometerKm >= 0) { "Service odometer must be nonnegative and finite" }
            require(distanceIntervalKm.isFinite() && distanceIntervalKm > 0) { "Distance interval must be positive and finite" }
            require((lastServiceOdometerKm + distanceIntervalKm).isFinite()) { "Next service odometer must be finite" }
        }
        require(dateInterval == null || (!dateInterval.isZero && !dateInterval.isNegative)) { "Date interval must be positive" }
    }
}

data class ServiceDue(
    val odometerKm: Double?,
    val date: LocalDate?,
    val dueByDistance: Boolean?,
    val dueByDate: Boolean?,
) {
    val isDue: Boolean get() = dueByDistance == true || dueByDate == true
}

object ServiceReminders {
    /** A null due flag indicates an unconfigured interval or unavailable odometer. */
    fun nextDue(reminder: ServiceReminder, currentOdometerKm: Double?, today: LocalDate): ServiceDue {
        require(currentOdometerKm == null || (currentOdometerKm.isFinite() && currentOdometerKm >= 0)) {
            "Current odometer must be nonnegative and finite"
        }
        val lastOdometer = reminder.lastServiceOdometerKm
        val distanceInterval = reminder.distanceIntervalKm
        val dueOdometer = if (lastOdometer != null && distanceInterval != null) lastOdometer + distanceInterval else null
        val lastDate = reminder.lastServiceDate
        val dateInterval = reminder.dateInterval
        val dueDate = if (lastDate != null && dateInterval != null) lastDate.plus(dateInterval) else null
        return ServiceDue(
            odometerKm = dueOdometer,
            date = dueDate,
            dueByDistance = if (dueOdometer != null && currentOdometerKm != null) currentOdometerKm >= dueOdometer else null,
            dueByDate = dueDate?.let { !today.isBefore(it) },
        )
    }
}
