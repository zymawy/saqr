package app.mycar.ui.screens.dash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mycar.ui.Nav
import app.mycar.ui.components.AreaChart
import app.mycar.ui.components.CardTitle
import app.mycar.ui.components.Ic
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.Pill
import app.mycar.ui.components.T
import app.mycar.ui.components.Tone
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarSnapshot
import app.mycar.ui.data.Settings
import app.mycar.ui.data.Trip
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.format.NO_READING
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.ceil

/** Trip list on the reading side, the chosen trip's detail beside it. */
@Composable
internal fun TripsTab(deps: AppDeps, car: CarSnapshot, settings: Settings, today: LocalDate, nav: Nav) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val selected = car.trips.firstOrNull { it.id == nav.tripId } ?: car.trips.firstOrNull()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        McCard(Modifier.width(1040.dp).fillMaxHeight()) {
            CardTitle(t("Trips"), t("Recorded automatically when the car starts and stops moving"))
            Column(Modifier.weight(1f).padding(vertical = 12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (car.trips.isEmpty()) Muted(t("No trips recorded yet. Trips start and stop with the car."), style = McType.body)
                var day: LocalDate? = null
                car.trips.forEach { trip ->
                    if (trip.date != day) {
                        day = trip.date
                        Muted(fmt.day(trip.date, today).uppercase(), Modifier.padding(start = 4.dp, top = 10.dp), style = McType.sub.copy(fontWeight = FontWeight.ExtraBold))
                    }
                    TripRow(trip, trip.id == selected?.id, tripCost(trip, settings)) { nav.tripId = trip.id }
                }
            }
            McButton(
                t("Export CSV"),
                {
                    scope.launch {
                        val file = deps.car.exportTripsCsv()
                        toast(if (file != null) "${tr("Saved", lang)}: $file" else tr("Could not save the file", lang))
                    }
                },
                Modifier.fillMaxWidth(), icon = McIcon.DOWNLOAD, enabled = car.trips.isNotEmpty(),
            )
        }
        if (selected != null) TripDetail(selected, tripCost(selected, settings), today, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun TripRow(trip: Trip, on: Boolean, cost: Double?, onClick: () -> Unit) {
    val c = Mc.colors
    val fmt = LocalFmt.current
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 104.dp).clip(shape).background(if (on) c.accent.copy(alpha = 0.14f) else c.surface2)
            .border(3.dp, if (on) c.accent else Color.Transparent, shape)
            .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 22.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(trip.time, Modifier.width(92.dp), style = McType.bodyBold)
        Column(Modifier.weight(1f)) {
            T(tripTitle(trip, LocalLang.current), maxLines = 1)
            val average = trip.avgKmh?.let { " - ${t("avg")} ${fmt.speed(it)}" }.orEmpty()
            Muted("${fmt.dur(trip.minutes)}$average", style = McType.small, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            T(fmt.dist(trip.km, 1), style = McType.rowTitle, maxLines = 1)
            if (cost != null) Muted(fmt.sar(cost), style = McType.small, maxLines = 1)
        }
    }
}

@Composable
private fun TripDetail(trip: Trip, cost: Double?, today: LocalDate, modifier: Modifier = Modifier) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    McCard(modifier) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                CardTitle(tripTitle(trip, lang), "${fmt.day(trip.date, today)} ${trip.time}", Modifier.weight(1f))
                Pill(fmt.dist(trip.km, 1), tone = Tone.Accent)
                Pill(fmt.dur(trip.minutes))
            }
            RouteMap(trip.route, Modifier.fillMaxWidth().height(250.dp))
            if (trip.speedsKmh.size > 1) {
                Muted("${t("Speed")} (${fmt.speedUnit})")
                val top = fmt.distValue(trip.maxKmh ?: trip.speedsKmh.max())
                AreaChart(
                    trip.speedsKmh.map { fmt.distValue(it) }, Modifier.fillMaxWidth().height(235.dp),
                    max = ceil(top / 40) * 40, xLabel = "${t("minutes")} 0-${trip.minutes}", description = t("Speed"),
                )
            }
            val stats = listOf(
                Triple(McIcon.GAUGE, fmt.speed(trip.avgKmh), t("Average")),
                Triple(McIcon.GAUGE, fmt.speed(trip.maxKmh), t("Top speed")),
                Triple(McIcon.CLOCK, trip.idleMinutes?.let { fmt.dur(it) } ?: NO_READING, t("Idle time")),
                Triple(McIcon.FUEL, trip.fuelLiters?.let { fmt.liters(it) } ?: NO_READING, t("Fuel")),
                Triple(McIcon.COIN, cost?.let { fmt.sar(it) } ?: NO_READING, t("Cost")),
                Triple(McIcon.MOUNTAIN, trip.climbM?.let { "+$it ${t("m")}" } ?: NO_READING, t("Climb")),
                Triple(McIcon.UP, trip.style?.let { "${it.harshAccelerationCount} / ${it.harshBrakingCount}" } ?: NO_READING, t("Hard accel / brake")),
                Triple(McIcon.FUEL, trip.litersPer100?.let { fmt.n(it, 1) } ?: NO_READING, t("L/100 km")),
            )
            stats.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (icon, value, label) -> SmallStat(icon, value, label, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SmallStat(icon: McIcon, value: String, label: String, modifier: Modifier = Modifier) {
    val c = Mc.colors
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(c.surface2).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ic(icon, 34.dp, tint = c.accent)
        Column {
            T(value, style = McType.bodyBold, maxLines = 1)
            Muted(label, style = McType.tiny, maxLines = 1)
        }
    }
}

/**
 * Route line on a plain grid.
 * ponytail: no map tiles. Swap for an offline map view when the map source is chosen.
 */
@Composable
private fun RouteMap(route: List<Pair<Float, Float>>, modifier: Modifier = Modifier) {
    val c = Mc.colors
    val shape = RoundedCornerShape(22.dp)
    val label = t("Route map placeholder")
    Canvas(modifier.clip(shape).background(c.surface2).border(2.dp, c.line, shape).semantics { contentDescription = label }) {
        val thin = 2.dp.toPx()
        for (i in 1..9) drawLine(c.line, Offset(size.width * i / 9.1f, 0f), Offset(size.width * i / 9.1f, size.height), thin)
        for (i in 1..2) drawLine(c.line, Offset(0f, size.height * i / 2.2f), Offset(size.width, size.height * i / 2.2f), thin)
        if (route.size < 2) return@Canvas
        val points = route.map { (x, y) -> Offset(x * size.width, y * size.height) }
        val line = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(line, c.accent, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(c.good, 16.dp.toPx(), points.first())
        drawCircle(c.bad, 16.dp.toPx(), points.last())
    }
}
