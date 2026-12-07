package app.mycar.data

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CsvExporterTest {
    @Test
    fun `empty export contains the header and a CRLF terminator`() {
        val csv = CsvExporter.export(emptyList(), emptyList(), emptyList(), emptyList())

        assertEquals("$HEADER\r\n", csv)
    }

    @Test
    fun `records use one rectangular schema and preserve values and input order`() {
        val csv = CsvExporter.export(
            trips = listOf(TripEntity(1_000, 5_000, null, 6), TripEntity(500, 4_500, 1.25, 5)),
            fuelFills = listOf(FuelFillEntity(7_000, 60.0, 95.0, 21.0, 9)),
            idleSessions = listOf(IdleSessionEntity(6_000, 950, 0.02, 8)),
            serviceItems = listOf(ServiceItemEntity("Oil change", 12_000.0, 5_000.0, "2026-01-31", "P1M", 3)),
        )
        val rows = csv.removeSuffix("\r\n").split("\r\n").map { it.split(',') }
        val header = HEADER.split(',')

        assertEquals(header, rows.first())
        assertTrue(rows.all { it.size == header.size })
        assertEquals(listOf("trip", "trip", "fuel_fill", "idle_session", "service_item"), rows.drop(1).map { it[0] })
        assertEquals(listOf("6", "5", "9", "8", "3"), rows.drop(1).map { it[1] })
        assertEquals("", rows[1][header.indexOf("distance_km")])
        assertEquals("1.25", rows[2][header.indexOf("distance_km")])
        assertEquals("4000", rows[2][header.indexOf("duration_ms")])
        assertEquals("21.0", rows[3][header.indexOf("added_liters")])
        assertEquals("0.02", rows[4][header.indexOf("estimated_fuel_liters")])
        assertEquals("P1M", rows[5][header.indexOf("date_interval")])
    }

    @Test
    fun `commas quotes and newlines stay in one escaped cell`() {
        val csv = exportServiceName("Oil, \"filter\"\r\ncheck")

        assertTrue(csv.startsWith("$HEADER\r\nservice_item,3,\"Oil, \"\"filter\"\"\r\ncheck\","))
    }

    @Test
    fun `spreadsheet formula prefixes are neutralized in names`() {
        for (prefix in listOf("=", "+", "-", "@", "  =", "\uFF1D")) {
            val csv = exportServiceName("${prefix}1+2")

            assertTrue(csv.startsWith("$HEADER\r\nservice_item,3,'${prefix}1+2,"))
        }
    }

    @Test
    fun `manual fill exports price and leaves sensor levels empty`() {
        val fill = loggedFuelFill(8_000, 36.5, BigDecimal("2.335"))

        val csv = CsvExporter.export(emptyList(), listOf(fill), emptyList(), emptyList())
        val cells = csv.removeSuffix("\r\n").substringAfter("\r\n").split(',')
        val header = HEADER.split(',')

        assertEquals("", cells[header.indexOf("level_before_pct")])
        assertEquals("", cells[header.indexOf("level_after_pct")])
        assertEquals("36.5", cells[header.indexOf("added_liters")])
        assertEquals("2.335", cells[header.indexOf("price_per_liter")])
    }

    private fun exportServiceName(name: String) = CsvExporter.export(
        emptyList(), emptyList(), emptyList(), listOf(ServiceItemEntity(name, 12_000.0, 5_000.0, null, null, 3)),
    )

    private companion object {
        const val HEADER = "record_type,id,name,started_at_ms,ended_at_ms,duration_ms,distance_km,timestamp_ms," +
            "level_before_pct,level_after_pct,added_liters,estimated_fuel_liters,last_service_odometer_km," +
            "distance_interval_km,last_service_date,date_interval,price_per_liter"
    }
}
