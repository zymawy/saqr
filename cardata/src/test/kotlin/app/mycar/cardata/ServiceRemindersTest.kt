package app.mycar.cardata

import java.time.LocalDate
import java.time.Period
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServiceRemindersTest {
    @Test
    fun `an odometer reminder is due at the exact distance`() {
        val reminder = ServiceReminder(lastServiceOdometerKm = 12_500.0, distanceIntervalKm = 5_000.0)
        val today = LocalDate.of(2026, 6, 1)

        val before = ServiceReminders.nextDue(reminder, 17_499.0, today)
        val exact = ServiceReminders.nextDue(reminder, 17_500.0, today)

        assertEquals(ServiceDue(17_500.0, null, false, null), before)
        assertEquals(ServiceDue(17_500.0, null, true, null), exact)
        assertTrue(exact.isDue)
    }

    @Test
    fun `one calendar month from the end of January lands on leap day`() {
        val reminder = ServiceReminder(lastServiceDate = LocalDate.of(2024, 1, 31), dateInterval = Period.ofMonths(1))
        val leapDay = LocalDate.of(2024, 2, 29)

        val status = ServiceReminders.nextDue(reminder, null, leapDay)

        assertEquals(ServiceDue(null, leapDay, null, true), status)
        assertTrue(status.isDue)
    }

    @Test
    fun `either interval can make service due when the other remains open or unknown`() {
        val reminder = ServiceReminder(
            lastServiceOdometerKm = 10_000.0,
            distanceIntervalKm = 5_000.0,
            lastServiceDate = LocalDate.of(2026, 1, 1),
            dateInterval = Period.ofYears(1),
        )
        val dueDate = LocalDate.of(2027, 1, 1)

        val dueByDistance = ServiceReminders.nextDue(reminder, 16_000.0, dueDate.minusDays(1))
        val dueByDate = ServiceReminders.nextDue(reminder, null, dueDate.plusDays(1))
        val stillOpen = ServiceReminders.nextDue(reminder, null, dueDate.minusDays(1))

        assertEquals(ServiceDue(15_000.0, dueDate, true, false), dueByDistance)
        assertEquals(ServiceDue(15_000.0, dueDate, null, true), dueByDate)
        assertTrue(dueByDistance.isDue)
        assertTrue(dueByDate.isDue)
        assertFalse(stillOpen.isDue)
    }

    @Test
    fun `rejects incomplete or nonpositive service schedules`() {
        val date = LocalDate.of(2026, 1, 1)

        assertFailsWith<IllegalArgumentException> { ServiceReminder() }
        assertFailsWith<IllegalArgumentException> { ServiceReminder(lastServiceOdometerKm = 12_000.0) }
        assertFailsWith<IllegalArgumentException> { ServiceReminder(lastServiceDate = date, dateInterval = Period.ZERO) }
    }
}
