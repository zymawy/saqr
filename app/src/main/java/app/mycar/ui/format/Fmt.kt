package app.mycar.ui.format

import androidx.compose.runtime.staticCompositionLocalOf
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.tr
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class DistUnit { KM, MI }
enum class TempUnit { C, F }
enum class PressUnit { BAR, PSI, KPA }

data class Units(val dist: DistUnit = DistUnit.KM, val temp: TempUnit = TempUnit.C, val press: PressUnit = PressUnit.BAR)

const val NO_READING = "--"
private const val KM_TO_MI = 0.621371

/** Number and unit formatting driven by the Settings units block. Digits stay Western in Arabic, as in the mockup. */
class Fmt(val units: Units = Units(), val lang: Lang = Lang.EN) {
    private fun w(text: String) = tr(text, lang)
    private val locale: Locale get() = if (lang == Lang.AR) Locale.forLanguageTag("ar") else Locale.ENGLISH

    fun n(value: Double, decimals: Int = 0): String = String.format(Locale.US, "%,.${decimals}f", value)

    fun distValue(km: Double): Double = if (units.dist == DistUnit.KM) km else km * KM_TO_MI
    val distUnit: String get() = w(if (units.dist == DistUnit.KM) "km" else "mi")
    val speedUnit: String get() = w(if (units.dist == DistUnit.KM) "km/h" else "mph")

    fun dist(km: Double?, decimals: Int = 0): String = km?.let { "${n(distValue(it), decimals)} $distUnit" } ?: NO_READING
    fun speed(kmh: Double?): String = kmh?.let { "${n(distValue(it))} $speedUnit" } ?: NO_READING

    fun temp(celsius: Double?): String = when {
        celsius == null -> NO_READING
        units.temp == TempUnit.C -> "${n(celsius)}°C"
        else -> "${n(celsius * 1.8 + 32)}°F"
    }

    fun press(kpa: Double?): String = when {
        kpa == null -> NO_READING
        units.press == PressUnit.BAR -> "${n(kpa / 100, 2)} ${w("bar")}"
        units.press == PressUnit.PSI -> "${n(kpa * 0.145038)} ${w("psi")}"
        else -> "${n(kpa)} ${w("kPa")}"
    }

    fun sar(value: Double, decimals: Int = 2): String = "${n(value, decimals)} ${w("SAR")}"
    fun sar(value: BigDecimal, decimals: Int = 2): String = sar(value.toDouble(), decimals)
    fun liters(liters: Double, decimals: Int = 1): String = "${n(liters, decimals)} ${w("L")}"

    fun dur(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "$h ${w("h")} $m ${w("min")}" else "$m ${w("min")}"
    }

    fun date(date: LocalDate, pattern: String = "d MMM"): String = DateTimeFormatter.ofPattern(pattern, locale).format(date)

    /** Today, Yesterday, or a short weekday date. */
    fun day(date: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(date, today)) {
        0L -> w("Today")
        1L -> w("Yesterday")
        else -> date(date, "EEE d MMM")
    }
}

val LocalFmt = staticCompositionLocalOf { Fmt() }
