package app.mycar.ui

import app.mycar.ui.format.DistUnit
import app.mycar.ui.format.Fmt
import app.mycar.ui.format.NO_READING
import app.mycar.ui.format.PressUnit
import app.mycar.ui.format.TempUnit
import app.mycar.ui.format.Units
import app.mycar.ui.i18n.Lang
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class FmtTest {
    private val metric = Fmt()
    private val imperial = Fmt(Units(DistUnit.MI, TempUnit.F, PressUnit.PSI))
    private val arabic = Fmt(lang = Lang.AR)

    @Test
    fun `metric values`() {
        assertEquals("86.3 km", metric.dist(86.3, 1))
        assertEquals("38,420 km", metric.dist(38420.0))
        assertEquals("38°C", metric.temp(38.0))
        assertEquals("2.50 bar", metric.press(250.0))
        assertEquals("112 km/h", metric.speed(112.0))
        assertEquals("2.18 SAR", metric.sar(2.18))
        assertEquals("53.3 L", metric.liters(53.3))
    }

    @Test
    fun `imperial values`() {
        assertEquals("62 mi", imperial.dist(100.0))
        assertEquals("100°F", imperial.temp(37.8))
        assertEquals("36 psi", imperial.press(250.0))
        assertEquals("62 mph", imperial.speed(100.0))
        assertEquals("250 kPa", Fmt(Units(press = PressUnit.KPA)).press(250.0))
    }

    @Test
    fun `missing readings show a dash instead of a number`() {
        listOf(metric.dist(null), metric.temp(null), metric.press(null), metric.speed(null)).forEach { assertEquals(NO_READING, it) }
    }

    @Test
    fun `durations`() {
        assertEquals("44 min", metric.dur(44))
        assertEquals("2 h 12 min", metric.dur(132))
        assertEquals("0 min", metric.dur(0))
    }

    @Test
    fun `Arabic keeps Western digits and translates units`() {
        assertEquals("86.3 كم", arabic.dist(86.3, 1))
        assertEquals("2 س 12 د", arabic.dur(132))
        assertEquals("2.18 ريال", arabic.sar(2.18))
    }

    @Test
    fun `day names`() {
        val today = LocalDate.of(2026, 11, 27)
        assertEquals("Today", metric.day(today, today))
        assertEquals("Yesterday", metric.day(today.minusDays(1), today))
        assertEquals("Wed 25 Nov", metric.day(today.minusDays(2), today))
        assertEquals("أمس", arabic.day(today.minusDays(1), today))
        assertEquals("24 Nov", metric.date(LocalDate.of(2026, 11, 24)))
    }
}
