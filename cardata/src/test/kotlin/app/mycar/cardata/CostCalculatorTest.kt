package app.mycar.cardata

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CostCalculatorTest {
    @Test
    fun `uses the selected grade price for total cost and cost per 100 km`() {
        val calculator = CostCalculator(
            mapOf(FuelGrade.OCTANE_91 to BigDecimal("2.18"), FuelGrade.OCTANE_95 to BigDecimal("2.33")),
        )

        val costs = FuelGrade.entries.map { calculator.calculate(10.0, 200.0, it) }

        assertEquals(
            listOf(FuelCost(BigDecimal("21.80"), BigDecimal("10.90")), FuelCost(BigDecimal("23.30"), BigDecimal("11.65"))),
            costs,
        )
    }

    @Test
    fun `rounds per 100 km independently of the displayed total`() {
        val calculator = CostCalculator(mapOf(FuelGrade.OCTANE_95 to BigDecimal("2.335")))

        val cost = calculator.calculate(1.0, 50.0, FuelGrade.OCTANE_95)

        assertEquals(FuelCost(BigDecimal("2.34"), BigDecimal("4.67")), cost)
    }

    @Test
    fun `idle fuel has a cost and no per 100 km figure`() {
        val calculator = CostCalculator(mapOf(FuelGrade.OCTANE_91 to BigDecimal("2.18")))

        val cost = calculator.calculate(1.0, 0.0, FuelGrade.OCTANE_91)

        assertEquals(BigDecimal("2.18"), cost.total)
        assertNull(cost.per100Km)
    }

    @Test
    fun `missing price cannot silently become a zero cost`() {
        val calculator = CostCalculator(mapOf(FuelGrade.OCTANE_91 to BigDecimal("2.18")))

        assertFailsWith<IllegalArgumentException> { calculator.calculate(1.0, 0.0, FuelGrade.OCTANE_95) }
    }
}
