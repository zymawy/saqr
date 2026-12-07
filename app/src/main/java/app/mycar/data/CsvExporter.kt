package app.mycar.data

object CsvExporter {
    private enum class Column {
        RECORD_TYPE, ID, NAME, STARTED_AT_MS, ENDED_AT_MS, DURATION_MS, DISTANCE_KM, TIMESTAMP_MS,
        LEVEL_BEFORE_PCT, LEVEL_AFTER_PCT, ADDED_LITERS, ESTIMATED_FUEL_LITERS, LAST_SERVICE_ODOMETER_KM,
        DISTANCE_INTERVAL_KM, LAST_SERVICE_DATE, DATE_INTERVAL, PRICE_PER_LITER,
    }

    /** Exports all rows into one CSV, retaining the input order within each record type. */
    fun export(
        trips: List<TripEntity>,
        fuelFills: List<FuelFillEntity>,
        idleSessions: List<IdleSessionEntity>,
        serviceItems: List<ServiceItemEntity>,
    ): String = buildString {
        append(Column.entries.joinToString(",") { it.name.lowercase() }).append("\r\n")
        for (trip in trips) {
            appendRecord(
                "trip", trip.id,
                Column.STARTED_AT_MS to trip.startedAtMs,
                Column.ENDED_AT_MS to trip.endedAtMs,
                Column.DURATION_MS to (trip.endedAtMs - trip.startedAtMs),
                Column.DISTANCE_KM to trip.distanceKm,
            )
        }
        for (fill in fuelFills) {
            appendRecord(
                "fuel_fill", fill.id,
                Column.TIMESTAMP_MS to fill.timestampMs,
                Column.LEVEL_BEFORE_PCT to fill.levelBeforePct,
                Column.LEVEL_AFTER_PCT to fill.levelAfterPct,
                Column.ADDED_LITERS to fill.addedLiters,
                Column.PRICE_PER_LITER to fill.pricePerLiterDecimal,
            )
        }
        for (session in idleSessions) {
            appendRecord(
                "idle_session", session.id,
                Column.STARTED_AT_MS to session.startedAtMs,
                Column.DURATION_MS to session.durationMs,
                Column.ESTIMATED_FUEL_LITERS to session.estimatedFuelLiters,
            )
        }
        for (item in serviceItems) {
            appendRecord(
                "service_item", item.id,
                Column.NAME to item.name,
                Column.LAST_SERVICE_ODOMETER_KM to item.lastServiceOdometerKm,
                Column.DISTANCE_INTERVAL_KM to item.distanceIntervalKm,
                Column.LAST_SERVICE_DATE to item.lastServiceDateIso,
                Column.DATE_INTERVAL to item.dateIntervalIso,
            )
        }
    }

    private fun StringBuilder.appendRecord(type: String, id: Long, vararg fields: Pair<Column, Any?>) {
        val values = fields.toMap()
        append(Column.entries.joinToString(",") { column ->
            when (column) {
                Column.RECORD_TYPE -> type
                Column.ID -> id.toString()
                else -> {
                    val value = values[column]
                    val text = if (value is String) spreadsheetText(value) else value?.toString().orEmpty()
                    escape(text)
                }
            }
        }).append("\r\n")
    }

    private fun escape(value: String): String = if (value.any { it in ",;\"\r\n\t" }) {
        "\"${value.replace("\"", "\"\"")}\""
    } else {
        value
    }

    private fun spreadsheetText(value: String): String {
        val first = value.trimStart().firstOrNull()
        val startsWithControl = value.firstOrNull()?.let { it in "\t\r\n" } == true
        return if (startsWithControl || (first != null && first in "=+-@\uFF1D\uFF0B\uFF0D\uFF20")) "'$value" else value
    }
}
