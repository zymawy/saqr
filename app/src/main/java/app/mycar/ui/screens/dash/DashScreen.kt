package app.mycar.ui.screens.dash

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.mycar.cardata.CostCalculator
import app.mycar.ui.DashTab
import app.mycar.ui.Nav
import app.mycar.ui.components.Badge
import app.mycar.ui.components.BarChart
import app.mycar.ui.components.CardTitle
import app.mycar.ui.components.Divider
import app.mycar.ui.components.Ic
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.Pill
import app.mycar.ui.components.T
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarSnapshot
import app.mycar.ui.data.Settings
import app.mycar.ui.data.Trip
import app.mycar.ui.data.label
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.format.NO_READING
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import java.time.LocalDate
import kotlin.math.roundToInt

/** Litres burned per minute parked with the engine and A/C on (1.7 L/h). */
const val IDLE_LITERS_PER_MIN = 0.028

fun idleLiters(minutes: Int): Double = (minutes * IDLE_LITERS_PER_MIN * 10).roundToInt() / 10.0

/** Fuel cost of a trip at the driver's current price, or null when the trip has no fuel figure. */
fun tripCost(trip: Trip, settings: Settings): Double? =
    trip.fuelLiters?.let { CostCalculator(settings.prices).calculate(it, trip.km ?: 0.0, settings.grade).total.toDouble() }

fun tripTitle(trip: Trip, lang: Lang): String = trip.name(lang) ?: "${tr("Trip", lang)} ${trip.time}"

/** Sum that stays unknown when no trip has the figure. */
internal fun List<Trip>.sumOrNull(pick: (Trip) -> Double?): Double? = mapNotNull(pick).takeIf { it.isNotEmpty() }?.sum()

/** My car dashboard: sub tabs over the recorded data. */
@Composable
fun DashScreen(deps: AppDeps, settings: Settings, nav: Nav) {
    val c = Mc.colors
    val car by deps.car.snapshot.collectAsState()
    val today = deps.car.now().toLocalDate()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashTab.entries.forEach { tab ->
                val on = tab == nav.dashTab
                val shape = RoundedCornerShape(20.dp)
                val fg = if (on) c.bg else c.muted
                Row(
                    Modifier.heightIn(min = 68.dp).clip(shape).background(if (on) c.text else Color.Transparent)
                        .border(2.dp, if (on) Color.Transparent else c.line, shape)
                        .clickable(role = Role.Tab) { nav.dashTab = tab }.padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ic(tab.icon, 32.dp, tint = fg)
                    T(t(tab.title), style = McType.label, color = fg, maxLines = 1)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (nav.dashTab) {
                DashTab.TODAY -> TodayTab(car, settings, today, nav)
                DashTab.TRIPS -> TripsTab(deps, car, settings, today, nav)
                DashTab.FUEL -> FuelTab(deps, car, settings, nav)
                DashTab.COST -> CostTab(car, settings, today)
                DashTab.HEALTH -> HealthTab(car)
                DashTab.SERVICE -> ServiceTab(deps, car, today)
                DashTab.OFFROAD -> OffRoadTab(car)
            }
        }
    }
}

@Composable
internal fun BigStat(icon: McIcon, value: String, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(26.dp)).background(Mc.colors.surface2).padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(icon, 84.dp)
        Column {
            T(value, style = McType.big, maxLines = 1)
            Muted(label, maxLines = 1)
        }
    }
}

@Composable
internal fun BigNumber(value: String, label: String? = null, modifier: Modifier = Modifier) = Column(modifier) {
    T(value, style = McType.huge, maxLines = 1)
    if (label != null) Muted(label)
}

@Composable
private fun TodayTab(car: CarSnapshot, settings: Settings, today: LocalDate, nav: Nav) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    val trips = car.trips.filter { it.date == today }
    val km = trips.sumOf { it.km ?: 0.0 }
    val fuel = trips.sumOrNull { it.fuelLiters }
    val cost = trips.sumOrNull { tripCost(it, settings) }
    val idle = trips.sumOf { it.idleMinutes ?: 0 }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Row(Modifier.weight(1.15f), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            McCard(Modifier.weight(1.35f).fillMaxHeight()) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(t("Today"), style = McType.h2)
                    Pill("${trips.size} ${t("trips")}")
                    Spacer(Modifier.weight(1f))
                    Muted(fmt.date(today, "EEE d MMM"))
                }
                Spacer(Modifier.weight(1f))
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        BigStat(McIcon.ROUTE, fmt.dist(km, 1), t("Distance"), Modifier.weight(1f))
                        BigStat(McIcon.CLOCK, fmt.dur(trips.sumOf { it.minutes }), t("Driving time"), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        BigStat(McIcon.COIN, cost?.let { fmt.sar(it) } ?: NO_READING, t("Fuel cost"), Modifier.weight(1f))
                        BigStat(McIcon.FUEL, fuel?.let { fmt.liters(it) } ?: NO_READING, t("Fuel used"), Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.weight(1f))
                val average = if (fuel != null && km > 0) "${fmt.n(fuel / km * 100, 1)} ${t("L/100 km")}" else NO_READING
                Muted("${t("Average")} $average - ${t("SAR/L")} ${settings.grade.label}: ${fmt.n(settings.price.toDouble(), 2)}")
            }
            McCard(Modifier.weight(1f).fillMaxHeight()) {
                CardTitle(t("This week"), "${t("Distance per day")} (${fmt.distUnit})")
                BarChart(
                    car.weekKm.map { fmt.distValue(it.value) }, car.weekKm.map { it.label.get(lang) },
                    Modifier.fillMaxSize(), highlight = car.weekKm.lastIndex, description = t("Distance per day"),
                )
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            McCard(Modifier.weight(1f).fillMaxHeight()) {
                CardTitle(t("Idle time"), t("Parked with the engine on"))
                BigNumber(fmt.dur(idle))
                Muted("${t("About")} ${fmt.liters(idleLiters(idle))} - ${fmt.sar(idleLiters(idle) * settings.price.toDouble())}")
            }
            McCard(Modifier.weight(1f).fillMaxHeight()) {
                CardTitle(t("Driving style"), t("Harsh events today"))
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    BigNumber("${trips.sumOf { it.style?.harshAccelerationCount ?: 0 }}", t("Hard accelerations"))
                    BigNumber("${trips.sumOf { it.style?.harshBrakingCount ?: 0 }}", t("Hard brakes"))
                }
            }
            McCard(Modifier.weight(1.2f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(t("Latest trips"), Modifier.weight(1f), style = McType.h2)
                    McButton(t("All trips"), { nav.dashTab = DashTab.TRIPS }, small = true)
                }
                if (trips.isEmpty()) Muted(t("No trips recorded yet. Trips start and stop with the car."), Modifier.padding(top = 16.dp), style = McType.body)
                trips.take(3).forEach { trip ->
                    Divider()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 84.dp).clickable(role = Role.Button) { nav.openTrip(trip.id) },
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        T(trip.time, Modifier.width(90.dp), style = McType.label)
                        T(tripTitle(trip, lang), Modifier.weight(1f), style = McType.label.copy(fontWeight = McType.body.fontWeight), maxLines = 1)
                        Muted(fmt.dist(trip.km, 1), style = McType.label, maxLines = 1)
                        Ic(McIcon.CHEV, 30.dp, flip = true)
                    }
                }
            }
        }
    }
}
