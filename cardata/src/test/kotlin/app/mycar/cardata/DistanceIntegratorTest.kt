package app.mycar.cardata

import kotlin.test.Test
import kotlin.test.assertEquals

class DistanceIntegratorTest {
    @Test
    fun `integrates variable and reverse speed when the odometer is absent`() {
        val integrator = DistanceIntegrator()
        val readings = listOf(sample(0, 0.0), sample(10_000, 72.0), sample(20_000, 0.0), sample(30_000, -36.0))

        val additions = readings.map(integrator::update)

        assertEquals(listOf(0.0, 0.1, 0.1, 0.05), additions)
        assertEquals(0.25, integrator.totalKm, 1e-9)
    }

    @Test
    fun `prefers odometer deltas and avoids counting fallback intervals twice`() {
        val integrator = DistanceIntegrator()
        val readings = listOf(
            sample(0, 36.0, odometerKm = 100.0),
            sample(10_000, 36.0),
            sample(20_000, 36.0, odometerKm = 100.25),
            sample(30_000, 36.0, odometerKm = 100.75),
            sample(40_000, 36.0, odometerKm = 5.0),
            sample(50_000, 36.0, odometerKm = 5.25),
        )

        val additions = readings.map(integrator::update)

        assertEquals(listOf(0.0, 0.1, 0.1, 0.5, 0.1, 0.25), additions)
        assertEquals(1.05, integrator.totalKm, 1e-9)
    }

    @Test
    fun `ignores late samples and does not estimate through a gap or missing speed`() {
        val integrator = DistanceIntegrator(maxSampleGapMs = 2_000)
        val readings = listOf(
            sample(0, 36.0), sample(6_000, 36.0), sample(5_000, 200.0),
            sample(7_000, 36.0), sample(8_000), sample(9_000, 36.0),
        )

        val additions = readings.map(integrator::update)

        assertEquals(listOf(0.0, 0.0, 0.0, 0.01, 0.0, 0.0), additions)
    }
}
