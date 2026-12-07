package app.mycar.data

import app.mycar.cardata.FuelEvent
import app.mycar.cardata.IdleTotals
import app.mycar.cardata.ServiceReminder
import app.mycar.cardata.TripEvent
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Period
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CarDataMappersTest {
    @Test
    fun `trip row keeps start stop and supplied distance`() {
        val trip = TripEvent.Stopped(1_000L, 51_000L)

        val row = trip.toEntity(distanceKm = 4.25)

        assertEquals(TripEntity(1_000L, 51_000L, 4.25), row)
        assertEquals(trip, row.toTripEvent())
        assertNull(trip.toEntity().distanceKm)
    }

    @Test
    fun `fuel fill row preserves before and after levels and liters`() {
        val event = FuelEvent(2_000L, 60.0, 95.0, 21.0)

        val row = event.toEntity()

        assertEquals(FuelFillEntity(2_000L, 60.0, 95.0, 21.0), row)
        assertEquals(event, row.toFuelEvent())
    }

    @Test
    fun `manual fill stores exact unit price without inventing sensor levels`() {
        val fill = loggedFuelFill(8_000, 36.5, BigDecimal("2.335"))

        assertEquals(FuelFillEntity(8_000, null, null, 36.5, pricePerLiterDecimal = "2.335"), fill)
        assertNull(fill.toFuelEvent())
    }

    @Test
    fun `manual fill rejects invalid amount or price`() {
        assertFailsWith<IllegalArgumentException> { loggedFuelFill(8_000, Double.NaN, BigDecimal.ONE) }
        assertFailsWith<IllegalArgumentException> { loggedFuelFill(8_000, 36.5, BigDecimal("-1.00")) }
    }

    @Test
    fun `idle row preserves measured time and estimated fuel with its start`() {
        val totals = IdleTotals(12_500L, 0.018)

        val row = totals.toEntity(startedAtMs = 3_000L)

        assertEquals(IdleSessionEntity(3_000L, 12_500L, 0.018), row)
        assertEquals(totals, row.toIdleTotals())
    }

    @Test
    fun `service row preserves calendar units and the editable record ID`() {
        val reminder = ServiceReminder(12_000.0, 7_500.0, LocalDate.of(2024, 1, 31), Period.of(0, 2, 3))

        val row = reminder.toEntity("Oil", id = 9L)

        assertEquals(ServiceItemEntity("Oil", 12_000.0, 7_500.0, "2024-01-31", "P2M3D", 9L), row)
        assertEquals(reminder, row.toReminder())
    }

    @Test
    fun `a date-only reminder leaves distance fields empty`() {
        val reminder = ServiceReminder(lastServiceDate = LocalDate.of(2026, 4, 10), dateInterval = Period.ofYears(1))

        val row = reminder.toEntity("Inspection")

        assertNull(row.lastServiceOdometerKm)
        assertNull(row.distanceIntervalKm)
        assertEquals(reminder, row.toReminder())
    }
}
