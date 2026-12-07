package app.mycar.cardata

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TripDetectorTest {
    @Test
    fun `ten minutes of stationary speed ends a trip without ignition or gear`() {
        val detector = TripDetector()
        val readings = listOf(
            sample(0, 30.0),
            sample(1_000, 0.0),
            sample(595_000, 0.0),
            sample(596_000, 15.0),
            sample(600_000, 0.0),
            sample(1_199_999, 0.0),
            sample(1_200_000, 0.0),
            sample(1_201_000, 20.0),
        )

        val observedEvents = readings.mapNotNull { reading ->
            detector.update(reading)?.let { reading.timestampMs to it }
        }

        assertEquals(
            listOf(
                0L to TripEvent.Started(0),
                1_200_000L to TripEvent.Stopped(0, 600_000),
                1_201_000L to TripEvent.Started(1_201_000),
            ),
            observedEvents,
        )
    }

    @Test
    fun `missing speed resets the configurable speed only stop timeout`() {
        val detector = TripDetector(TripDetectorConfig(speedOnlyStopTimeoutMs = 20_000))
        val readings = listOf(
            sample(0, 30.0),
            sample(1_000, 0.0),
            sample(15_000),
            sample(20_000, 0.0),
            sample(39_999, 0.0),
        )
        readings.forEach(detector::update)

        val stopped = detector.update(sample(40_000, 0.0))

        assertEquals(TripEvent.Stopped(0, 20_000), stopped)
    }

    @Test
    fun `an ignition off blip cannot borrow a speed only stop candidate`() {
        val detector = TripDetector()
        detector.update(sample(0, 30.0))
        detector.update(sample(1_000, 0.0))

        val stopped = detector.update(sample(100_000, 0.0, ignitionOn = false))

        assertNull(stopped)
    }

    @Test
    fun `stop and go traffic and parked ignition on idle stay in one trip`() {
        val detector = TripDetector()
        val readings = listOf(
            sample(0, 0.0, gear = Gear.PARK, ignitionOn = false),
            sample(1_000, 0.0, gear = Gear.PARK, ignitionOn = true),
            sample(10_000, 22.0, gear = Gear.DRIVE, ignitionOn = true),
            sample(15_000, 0.0, gear = Gear.DRIVE, ignitionOn = true),
            sample(21_000, 0.0, gear = Gear.DRIVE, ignitionOn = true),
            sample(25_000, 16.0, gear = Gear.DRIVE, ignitionOn = true),
            sample(30_000, 0.0, gear = Gear.PARK, ignitionOn = true),
            sample(40_000, 0.0, gear = Gear.PARK, ignitionOn = true),
            sample(45_000, 0.0, gear = Gear.PARK, ignitionOn = false),
            sample(50_000, 0.0, gear = Gear.PARK, ignitionOn = false),
        )

        val events = readings.mapNotNull(detector::update)

        assertEquals(listOf(TripEvent.Started(1_000), TripEvent.Stopped(1_000, 45_000)), events)
    }

    @Test
    fun `brief ignition off blips and late samples do not split a trip`() {
        val detector = TripDetector(TripDetectorConfig(stopConfirmationMs = 4_000))
        val readings = listOf(
            sample(0, 0.0, ignitionOn = true),
            sample(1_000, 0.0, ignitionOn = true),
            sample(2_000, 0.0, ignitionOn = false),
            sample(5_999, 0.0, ignitionOn = false),
            sample(6_000, 0.0, ignitionOn = true),
            sample(2_000, 0.0, ignitionOn = false),
            sample(10_000, 0.0, ignitionOn = false),
            sample(14_000, 0.0, ignitionOn = false),
            sample(15_000, 0.0, ignitionOn = true),
            sample(16_000, 0.0, ignitionOn = true),
        )

        val events = readings.mapNotNull(detector::update)

        assertEquals(listOf(TripEvent.Started(0), TripEvent.Stopped(0, 10_000), TripEvent.Started(15_000)), events)
        assertEquals(10_000L, (events[1] as TripEvent.Stopped).durationMs)
    }

    @Test
    fun `brief parked ignition on blip does not start a trip`() {
        val detector = TripDetector()
        val readings = listOf(
            sample(0, 0.0, gear = Gear.PARK, ignitionOn = false),
            sample(1_000, 0.0, gear = Gear.PARK, ignitionOn = true),
            sample(1_500, 0.0, gear = Gear.PARK, ignitionOn = false),
            sample(2_000, 0.0, gear = Gear.PARK, ignitionOn = true),
            sample(3_000, 0.0, gear = Gear.PARK, ignitionOn = true),
        )

        val events = readings.mapNotNull(detector::update)

        assertEquals(listOf(TripEvent.Started(2_000)), events)
    }

    @Test
    fun `motion and park support trips when ignition is unavailable`() {
        val detector = TripDetector()
        val readings = listOf(
            sample(0, 0.0, gear = Gear.PARK),
            sample(1_000, -8.0, gear = Gear.REVERSE),
            sample(3_000, 0.0, gear = Gear.DRIVE),
            sample(10_000, 0.0, gear = Gear.DRIVE),
            sample(15_000, 0.0, gear = Gear.PARK),
            sample(20_000, 0.0, gear = Gear.PARK),
        )

        val events = readings.mapNotNull(detector::update)

        assertEquals(listOf(TripEvent.Started(1_000), TripEvent.Stopped(1_000, 15_000)), events)
    }
}
