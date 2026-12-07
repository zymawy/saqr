package app.mycar.cardata

import kotlin.test.Test
import kotlin.test.assertEquals

class IdleTrackerTest {
    @Test
    fun `counts ignition on stops and applies the configured fuel burn rate`() {
        val tracker = IdleTracker(idleBurnLitersPerHour = 3.6)
        val readings = listOf(
            sample(0, 0.0, gear = Gear.PARK, ignitionOn = true),
            sample(3_000, 20.0, gear = Gear.DRIVE, ignitionOn = true),
            sample(5_000, 0.0, gear = Gear.DRIVE, ignitionOn = true),
            sample(7_000, 0.0, gear = Gear.PARK, ignitionOn = false),
            sample(15_000, 0.0, gear = Gear.PARK, ignitionOn = false),
        )

        val totals = readings.map(tracker::update)

        assertEquals(listOf(0L, 3_000L, 3_000L, 5_000L, 5_000L), totals.map { it.durationMs })
        assertEquals(0.005, totals.last().estimatedFuelLiters, 1e-9)
    }

    @Test
    fun `missing speed falls back to park and gaps add no idle time`() {
        val tracker = IdleTracker(idleBurnLitersPerHour = 1.0, maxSampleGapMs = 1_500)
        val readings = listOf(
            sample(0, gear = Gear.PARK, ignitionOn = true),
            sample(4_000, gear = Gear.PARK, ignitionOn = true),
            sample(3_500, 20.0, ignitionOn = true),
            sample(5_000, gear = Gear.DRIVE, ignitionOn = true),
            sample(6_000, gear = Gear.PARK),
            sample(7_000, gear = Gear.PARK, ignitionOn = false),
        )

        val totals = readings.map(tracker::update)

        assertEquals(listOf(0L, 0L, 0L, 1_000L, 1_000L, 1_000L), totals.map { it.durationMs })
    }
}
