package app.mycar.cardata

import kotlin.test.Test
import kotlin.test.assertEquals

class DrivingStyleTest {
    @Test
    fun `counts each stretch of harsh acceleration or braking once`() {
        val style = DrivingStyle(DrivingStyleConfig(harshAccelerationMps2 = 3.5, harshBrakingMps2 = 3.5))
        val readings = listOf(0.0, 14.4, 28.8, 28.8, 43.2, 28.8, 14.4, 14.4, 0.0)
            .mapIndexed { index, speed -> sample(index * 1_000L, speed) }

        val counts = readings.map(style::update)

        assertEquals(
            listOf(
                DrivingCounts(0, 0), DrivingCounts(1, 0), DrivingCounts(1, 0),
                DrivingCounts(1, 0), DrivingCounts(2, 0), DrivingCounts(2, 1),
                DrivingCounts(2, 1), DrivingCounts(2, 1), DrivingCounts(2, 2),
            ),
            counts,
        )
    }

    @Test
    fun `applies independent thresholds to the elapsed speed change`() {
        val style = DrivingStyle(DrivingStyleConfig(harshAccelerationMps2 = 5.0, harshBrakingMps2 = 3.0))
        val readings = listOf(sample(0, 0.0), sample(500, -7.2), sample(1_000, 0.0))

        val counts = readings.map(style::update)

        assertEquals(listOf(DrivingCounts(0, 0), DrivingCounts(0, 0), DrivingCounts(0, 1)), counts)
    }

    @Test
    fun `late and missing readings or a long gap do not invent events`() {
        val style = DrivingStyle(DrivingStyleConfig(harshAccelerationMps2 = 1.0, maxSampleGapMs = 1_000))
        val readings = listOf(
            sample(0, 0.0), sample(2_000, 72.0), sample(1_500, 0.0),
            sample(3_000, 72.0), sample(4_000), sample(5_000, 0.0),
        )

        val counts = readings.map(style::update)

        assertEquals(List(6) { DrivingCounts(0, 0) }, counts)
    }
}
