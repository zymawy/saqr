package app.mycar.ui.screens.dash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.cardata.FuelGrade
import app.mycar.ui.Nav
import app.mycar.ui.Route
import app.mycar.ui.components.BarChart
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.CardTitle
import app.mycar.ui.components.DialogAction
import app.mycar.ui.components.Divider
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McDialog
import app.mycar.ui.components.McField
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.Pill
import app.mycar.ui.components.SegOption
import app.mycar.ui.components.Segmented
import app.mycar.ui.components.StatLine
import app.mycar.ui.components.T
import app.mycar.ui.components.Tone
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarSnapshot
import app.mycar.ui.data.FillUp
import app.mycar.ui.data.Settings
import app.mycar.ui.data.label
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.format.NO_READING
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.McType
import java.math.BigDecimal
import java.time.LocalDate

private val FILL_COLUMNS = listOf(1f, 2.4f, 0.8f, 1f, 1f, 1.2f, 1.4f)

/** Parses what the driver typed as litres. Accepts a comma as the decimal mark; null when not a positive number. */
fun parseLiters(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && it <= 500 }

/** Fill-ups the driver logs at the pump. The car does not share its fuel level, so nothing is detected. */
@Composable
internal fun FuelTab(deps: AppDeps, car: CarSnapshot, settings: Settings, nav: Nav) {
    val fmt = LocalFmt.current
    var logging by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        McCard(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardTitle(t("Fill-ups"), t("Logged by you at the pump"), Modifier.weight(1f))
                McButton(t("Log a fill-up"), { logging = true }, icon = McIcon.PLUS, kind = ButtonKind.Primary)
            }
            FillRow(first = true) {
                listOf(k("Date"), k("Station"), k("Grade"), k("Liters"), k("SAR/L"), k("Total"), k("Odometer")).forEachIndexed { i, title ->
                    Muted(t(title), Modifier.weight(FILL_COLUMNS[i]), style = McType.tiny.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                }
            }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (car.fills.isEmpty()) Muted(t("No fill-ups yet. Log one after you fill the tank."), Modifier.padding(top = 16.dp), style = McType.body)
                car.fills.forEach { fill -> FillLine(fill) }
            }
        }
        McCard(Modifier.width(640.dp).fillMaxHeight()) {
            CardTitle(t("Fuel price"), t("Default prices, change them in Settings"))
            FuelGrade.entries.forEach { grade ->
                Row(Modifier.heightIn(min = 64.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(grade.label, tone = if (grade == FuelGrade.OCTANE_95) Tone.Accent else Tone.Neutral)
                    T("${fmt.sar(settings.prices[grade] ?: BigDecimal.ZERO)}/${t("L")}", style = McType.h2)
                }
            }
            Spacer(Modifier.height(10.dp))
            Divider()
            Spacer(Modifier.height(10.dp))
            val average = car.avgLitersPer100
            val tank = car.tankLiters
            StatLine(t("Average use"), average?.let { "${fmt.n(it, 1)} ${t("L/100 km")}" } ?: NO_READING, first = true)
            StatLine(t("Tank"), tank?.let { fmt.liters(it, 0) } ?: NO_READING)
            StatLine(t("Full tank range"), if (average != null && tank != null && average > 0) fmt.dist(tank / average * 100) else NO_READING)
            Spacer(Modifier.weight(1f))
            McButton(t("Edit prices"), { nav.go(Route.SETTINGS) }, Modifier.fillMaxWidth(), icon = McIcon.SLIDERS)
        }
    }
    if (logging) LogFillDialog(deps, settings) { logging = false }
}

@Composable
private fun FillRow(first: Boolean = false, content: @Composable RowScope.() -> Unit) {
    Column {
        if (!first) Divider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (first) 56.dp else 84.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun FillLine(fill: FillUp) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    val cell = McType.sub.copy(fontSize = 27.sp)
    FillRow {
        T(fmt.date(fill.date), Modifier.weight(FILL_COLUMNS[0]), style = cell, maxLines = 1)
        T(fill.station?.get(lang) ?: NO_READING, Modifier.weight(FILL_COLUMNS[1]), style = cell, maxLines = 1)
        Row(Modifier.weight(FILL_COLUMNS[2])) {
            val grade = fill.grade
            if (grade != null) Pill(grade.label, tone = if (grade == FuelGrade.OCTANE_95) Tone.Accent else Tone.Neutral)
        }
        T(fmt.n(fill.liters, 1), Modifier.weight(FILL_COLUMNS[3]), style = cell, maxLines = 1)
        T(fmt.n(fill.pricePerLiter.toDouble(), 2), Modifier.weight(FILL_COLUMNS[4]), style = cell, maxLines = 1)
        T(fmt.n(fill.total.toDouble(), 2), Modifier.weight(FILL_COLUMNS[5]), style = cell.copy(fontWeight = FontWeight.Bold), maxLines = 1)
        T(fmt.dist(fill.odometerKm), Modifier.weight(FILL_COLUMNS[6]), style = cell, maxLines = 1)
    }
}

/** Quick entry after a fill-up: litres and grade. The price comes from Settings. */
@Composable
private fun LogFillDialog(deps: AppDeps, settings: Settings, onDismiss: () -> Unit) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    val toast = LocalToast.current
    var litersText by remember { mutableStateOf("") }
    var grade by remember { mutableStateOf(settings.grade) }
    val liters = parseLiters(litersText)
    val price = settings.prices[grade] ?: BigDecimal.ZERO
    McDialog(
        t("Log a fill-up"), onDismiss,
        listOf(
            DialogAction(t("Cancel")),
            DialogAction(t("Save fill-up"), ButtonKind.Primary, McIcon.CHECK, enabled = liters != null) {
                if (liters != null) {
                    deps.car.logFill(liters, grade, price)
                    toast(tr("Fill-up saved", lang))
                }
            },
        ),
        width = 1000.dp,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            McField(litersText, { litersText = it }, Modifier.width(360.dp), t("Liters"), ltr = true, number = true)
            Muted(t("L"), style = McType.body)
            Segmented(
                FuelGrade.entries.map { SegOption("${it.label} - ${fmt.n((settings.prices[it] ?: BigDecimal.ZERO).toDouble(), 2)}") },
                grade.ordinal, { grade = FuelGrade.entries[it] }, label = t("Grade"),
            )
        }
        T("${t("Total")}: ${liters?.let { fmt.sar(price * it.toBigDecimal()) } ?: NO_READING}", style = McType.h2)
    }
}

@Composable
internal fun CostTab(car: CarSnapshot, settings: Settings, today: LocalDate) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    val price = settings.price.toDouble()
    val monthFills = car.fills.filter { it.date.year == today.year && it.date.month == today.month }
    val monthKm = car.trips.filter { it.date.year == today.year && it.date.month == today.month }.sumOf { it.km ?: 0.0 }
    val average = car.avgLitersPer100
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Row(Modifier.weight(1.3f), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            McCard(Modifier.weight(1.2f).fillMaxHeight()) {
                CardTitle(t("Monthly fuel cost"), t("SAR per month, this month so far"))
                BarChart(
                    car.monthlyCostSar.map { it.value }, car.monthlyCostSar.map { it.label.get(lang) },
                    Modifier.fillMaxSize(), highlight = car.monthlyCostSar.lastIndex, description = t("Monthly fuel cost"),
                )
            }
            McCard(Modifier.weight(1f).fillMaxHeight()) {
                T(t("Cost summary"), style = McType.h2)
                StatLine(t("This month"), fmt.sar(monthFills.sumOf { it.total }, 0), first = true)
                StatLine(t("Cost per 100 km"), average?.let { fmt.sar(it * price) } ?: NO_READING)
                StatLine(t("Cost per km"), average?.let { fmt.sar(it / 100 * price) } ?: NO_READING)
                StatLine(t("Distance this month"), fmt.dist(monthKm))
                StatLine(t("Fuel this month"), fmt.liters(monthFills.sumOf { it.liters }))
            }
        }
        McCard(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(60.dp), verticalAlignment = Alignment.CenterVertically) {
                Column {
                    CardTitle(t("Idle time"), t("Parked with the engine on, A/C running"))
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(50.dp)) {
                        BigNumber(fmt.dur(car.idleMonthMin), t("This month"))
                        BigNumber(fmt.liters(idleLiters(car.idleMonthMin)), fmt.sar(idleLiters(car.idleMonthMin) * price))
                    }
                }
                BarChart(
                    car.idleWeeksMin.map { it.value }, car.idleWeeksMin.map { it.label.get(lang) },
                    Modifier.weight(1f).fillMaxHeight(), description = t("Idle time"),
                ) { "${it.toInt()} ${tr("min", lang)}" }
            }
        }
    }
}
