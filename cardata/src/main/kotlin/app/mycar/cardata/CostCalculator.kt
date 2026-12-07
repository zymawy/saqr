package app.mycar.cardata

import java.math.BigDecimal
import java.math.RoundingMode

enum class FuelGrade { OCTANE_91, OCTANE_95 }

data class FuelCost(val total: BigDecimal, val per100Km: BigDecimal?)

class CostCalculator(pricesPerLiter: Map<FuelGrade, BigDecimal>) {
    private val prices = pricesPerLiter.toMap()

    init {
        require(prices.values.all { it.signum() >= 0 }) { "Fuel prices must be nonnegative" }
    }

    /** Returns costs rounded to two decimals in the currency used by the configured prices. */
    fun calculate(fuelUsedLiters: Double, distanceKm: Double, grade: FuelGrade): FuelCost {
        require(fuelUsedLiters.isFinite() && fuelUsedLiters >= 0) { "Fuel used must be nonnegative and finite" }
        require(distanceKm.isFinite() && distanceKm >= 0) { "Distance must be nonnegative and finite" }
        val price = requireNotNull(prices[grade]) { "No fuel price configured for $grade" }
        val rawCost = price * fuelUsedLiters.toBigDecimal()
        val per100Km = if (distanceKm > 0) {
            (rawCost * BigDecimal(100)).divide(distanceKm.toBigDecimal(), 2, RoundingMode.HALF_UP)
        } else {
            null
        }
        return FuelCost(rawCost.setScale(2, RoundingMode.HALF_UP), per100Km)
    }
}
