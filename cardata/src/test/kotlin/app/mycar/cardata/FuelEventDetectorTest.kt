package app.mycar.cardata

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FuelEventDetectorTest {
    @Test
    fun `ignition off fill uses the level reached on the drive to the pump`() {
        val detector = FuelEventDetector()
        val readings = listOf(
            sample(0, 0.0, fuelLevelPct = 80.0, ignitionOn = true),
            sample(1_000, 60.0, fuelLevelPct = 76.0, ignitionOn = true),
            sample(2_000, 60.0, fuelLevelPct = 69.0, ignitionOn = true),
            sample(3_000, 50.0, fuelLevelPct = 61.0, ignitionOn = true),
            sample(4_000, 40.0, fuelLevelPct = 60.0, ignitionOn = true),
            sample(5_000, 15.0, fuelLevelPct = 60.0, ignitionOn = true),
            sample(6_000, 0.0, fuelLevelPct = 60.0, ignitionOn = false),
            sample(300_000, 0.0, fuelLevelPct = 95.0, ignitionOn = true),
            sample(301_000, 0.0, fuelLevelPct = 95.0, ignitionOn = true),
        )

        val events = readings.mapNotNull(detector::update)

        assertEquals(listOf(FuelEvent(300_000, 60.0, 95.0, 21.0)), events)
    }

    @Test
    fun `moving slosh spikes and a low dip before parking do not create a fill`() {
        val detector = FuelEventDetector()
        val readings = listOf(
            sample(0, 0.0, fuelLevelPct = 60.0),
            sample(1_000, 40.0, fuelLevelPct = 60.0),
            sample(2_000, 40.0, fuelLevelPct = 60.0),
            sample(3_000, 40.0, fuelLevelPct = 93.0),
            sample(4_000, 40.0, fuelLevelPct = 93.0),
            sample(5_000, 40.0, fuelLevelPct = 60.0),
            sample(6_000, 40.0, fuelLevelPct = 60.0),
            sample(7_000, 40.0, fuelLevelPct = 30.0),
            sample(8_000, 0.0, fuelLevelPct = 60.0),
            sample(9_000, 0.0, fuelLevelPct = 60.0),
        )

        val events = readings.mapNotNull(detector::update)

        assertTrue(events.isEmpty(), "Unexpected fill-ups: $events")
    }

    @Test
    fun `stable level jump while ignition is on records one fill up`() {
        val detector = FuelEventDetector()
        val readings = listOf(
            sample(0, 0.0, fuelLevelPct = 30.0, ignitionOn = true),
            sample(1_000, 0.0, fuelLevelPct = 30.5, ignitionOn = true),
            sample(2_000, 0.0, fuelLevelPct = 45.0, ignitionOn = true),
            sample(3_000, 0.0, fuelLevelPct = 60.0, ignitionOn = true),
            sample(4_000, 0.0, fuelLevelPct = 60.0, ignitionOn = true),
            sample(5_000, 0.0, fuelLevelPct = 60.4, ignitionOn = true),
        )

        val events = readings.mapNotNull(detector::update)

        assertEquals(listOf(FuelEvent(3_000, 30.0, 60.0, 18.0)), events)
    }

    @Test
    fun `spikes dips missing levels and moving slosh do not register as fuel`() {
        val detector = FuelEventDetector()
        val readings = listOf(
            sample(0, 0.0, fuelLevelPct = 50.0),
            sample(1_000, 0.0, fuelLevelPct = 30.0),
            sample(2_000, 0.0, fuelLevelPct = 50.1),
            sample(3_000, 0.0, fuelLevelPct = 60.0),
            sample(3_000, 0.0, fuelLevelPct = 60.0),
            sample(4_000, 0.0),
            sample(5_000, 0.0, fuelLevelPct = 60.0),
            sample(6_000, 0.0, fuelLevelPct = 50.0),
            sample(7_000, 40.0, fuelLevelPct = 40.0),
            sample(8_000, 40.0, fuelLevelPct = 40.0),
            sample(9_000, 40.0, fuelLevelPct = 60.0),
            sample(10_000, 40.0, fuelLevelPct = 60.0),
            sample(11_000, 0.0, fuelLevelPct = 50.0),
            sample(12_000, 0.0, fuelLevelPct = 50.0),
        )

        val events = readings.mapNotNull(detector::update)

        assertTrue(events.isEmpty(), "Unexpected fill-ups: $events")
    }

    @Test
    fun `stable lower reading becomes the baseline for a later refill`() {
        val detector = FuelEventDetector(FuelEventConfig(minimumIncreasePct = 8.0))
        val readings = listOf(
            sample(0, fuelLevelPct = 70.0),
            sample(1_000, fuelLevelPct = 37.0),
            sample(2_000, fuelLevelPct = 37.0),
            sample(3_000, fuelLevelPct = 43.0),
            sample(4_000, fuelLevelPct = 43.0),
            sample(5_000, fuelLevelPct = 62.0),
            sample(6_000, fuelLevelPct = 62.0),
        )

        val events = readings.mapNotNull(detector::update)

        assertEquals(listOf(FuelEvent(5_000, 37.0, 62.0, 15.0)), events)
    }

    @Test
    fun `a capacity change starts a new baseline`() {
        val detector = FuelEventDetector()
        val reading = sample(0, fuelLevelPct = 20.0)
        val changed = reading.copy(timestampMs = 1_000, fuelLitersCapacity = 45.0, fuelLevelPct = 50.0)

        val events = listOf(reading, changed, changed.copy(timestampMs = 2_000)).mapNotNull(detector::update)

        assertTrue(events.isEmpty())
    }
}
