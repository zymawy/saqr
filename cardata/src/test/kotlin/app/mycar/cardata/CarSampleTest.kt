package app.mycar.cardata

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CarSampleTest {
    @Test
    fun `battery is optional and a zero reading is retained`() {
        val combustionSample = CarSample(timestampMs = 1_000, fuelLitersCapacity = 60.0)
        val hybridSample = combustionSample.copy(timestampMs = 2_000, batteryPct = 0.0)

        assertNull(combustionSample.batteryPct)
        assertEquals(0.0, hybridSample.batteryPct)
    }

    @Test
    fun `rejects invalid telemetry rather than allowing it into a detector`() {
        val valid = sample(1_000)
        val invalidSamples = listOf(
            { valid.copy(timestampMs = -1) },
            { valid.copy(speedKmh = Double.POSITIVE_INFINITY) },
            { valid.copy(fuelLevelPct = 101.0) },
            { valid.copy(fuelLitersCapacity = 0.0) },
            { valid.copy(odometerKm = -1.0) },
            { valid.copy(batteryPct = Double.NaN) },
        )

        for (invalidSample in invalidSamples) {
            assertFailsWith<IllegalArgumentException> { invalidSample() }
        }
    }
}
