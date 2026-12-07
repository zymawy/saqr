package app.mycar.ui.screens.dash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.ui.components.Badge
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.CardTitle
import app.mycar.ui.components.DialogAction
import app.mycar.ui.components.Divider
import app.mycar.ui.components.Ic
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McDialog
import app.mycar.ui.components.McField
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.Pill
import app.mycar.ui.components.T
import app.mycar.ui.components.Tone
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarSnapshot
import app.mycar.ui.data.ServiceItem
import app.mycar.ui.data.serviceProgress
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import java.time.LocalDate

/** Shown in place of a status when the car refuses the reading. */
internal val NOT_SHARED = k("Not shared by the car")

private const val LOW_TIRE_KPA = 230.0

/** Tires, temperatures and battery. The car shares none of them with apps yet, so cards keep their place and hide numbers. */
@Composable
internal fun HealthTab(car: CarSnapshot) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    val health = car.health
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        McCard(Modifier.width(600.dp).fillMaxHeight()) {
            CardTitle(t("Tire pressure"), "${t("Recommended")} ${fmt.press(health.recommendedKpa)}")
            // The car is drawn from above, front at the top. Left tires stay on the left in Arabic.
            val direction = LocalLayoutDirection.current
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.padding(top = 20.dp).align(Alignment.CenterHorizontally).size(520.dp, 760.dp)) {
                    val c = Mc.colors
                    Canvas(Modifier.fillMaxSize()) {
                        val u = size.width / 300f
                        val top = (size.height - 560 * u) / 2
                        drawRoundRect(c.surface2, Offset(60 * u, top + 20 * u), Size(180 * u, 520 * u), CornerRadius(80 * u))
                        drawRoundRect(c.line, Offset(60 * u, top + 20 * u), Size(180 * u, 520 * u), CornerRadius(80 * u), style = Stroke(4 * u))
                        drawPath(Path().apply { moveTo(85 * u, top + 130 * u); quadraticTo(150 * u, top + 100 * u, 215 * u, top + 130 * u) }, c.line, style = Stroke(4 * u))
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        val tires = health.tiresKpa
                        Tire(k("Front left"), tires.frontLeft, Modifier.align(AbsoluteAlignment.TopLeft).padding(top = 70.dp))
                        Tire(k("Front right"), tires.frontRight, Modifier.align(AbsoluteAlignment.TopRight).padding(top = 70.dp))
                        Tire(k("Rear left"), tires.rearLeft, Modifier.align(AbsoluteAlignment.BottomLeft).padding(bottom = 70.dp))
                        Tire(k("Rear right"), tires.rearRight, Modifier.align(AbsoluteAlignment.BottomRight).padding(bottom = 70.dp))
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(26.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                val coolant = health.coolantC
                val battery = health.battery12V
                val outside = health.outsideC
                Metric(McIcon.THERMO, fmt.temp(coolant), t("Coolant"), coolant?.let { if (it < 105) k("Normal") to Tone.Good else k("High") to Tone.Warn }, Modifier.weight(1f))
                Metric(McIcon.BATTERY, battery?.let { "${fmt.n(it, 1)} V" } ?: fmt.temp(null), t("12V battery"), battery?.let { if (it >= 12.2) k("Healthy") to Tone.Good else k("Low") to Tone.Warn }, Modifier.weight(1f))
                Metric(McIcon.SUN, fmt.temp(outside), t("Outside"), outside?.let { if (it >= 35) k("Very hot") to Tone.Warn else k("Normal") to Tone.Good }, Modifier.weight(1f))
                Metric(McIcon.FUEL, fmt.dist(health.rangeKm), t("Fuel range"), health.fuelPct?.let { "$it%" to Tone.Neutral }, Modifier.weight(1f))
            }
            McCard(Modifier.weight(1f).fillMaxWidth()) {
                T(t("Warning history"), style = McType.h2)
                if (health.warnings.isEmpty()) Muted(t("No warnings recorded."), Modifier.padding(top = 16.dp), style = McType.body)
                health.warnings.forEachIndexed { i, warning ->
                    if (i > 0) Divider()
                    Row(Modifier.heightIn(min = 84.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Ic(if (warning.severe) McIcon.WARN else McIcon.INFO, 36.dp, tint = if (warning.severe) Mc.colors.warn else Mc.colors.text)
                        T(warning.text.get(lang), Modifier.weight(1f), style = McType.label.copy(fontWeight = McType.body.fontWeight), maxLines = 1)
                        Muted(warning.age.get(lang), style = McType.label, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tire(position: String, kpa: Double?, modifier: Modifier = Modifier) {
    val c = Mc.colors
    val low = kpa != null && kpa < LOW_TIRE_KPA
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.width(210.dp).clip(shape).background(c.surface2).border(3.dp, if (low) c.warn else c.line, shape).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Muted(t(position), style = McType.tiny, maxLines = 1)
        T(LocalFmt.current.press(kpa), style = McType.h2.copy(fontSize = 38.sp), maxLines = 1)
        when {
            kpa == null -> Muted(t("Not shared"), style = McType.tiny, maxLines = 1)
            low -> Pill(t("Low"), icon = McIcon.WARN, tone = Tone.Warn)
            else -> Pill("OK", icon = McIcon.CHECK, tone = Tone.Good)
        }
    }
}

/** One reading with its status. A null [status] means the car did not share the value. */
@Composable
internal fun Metric(icon: McIcon, value: String, label: String, status: Pair<String, Tone>?, modifier: Modifier = Modifier) {
    McCard(modifier) {
        Badge(icon, 84.dp, Modifier.padding(bottom = 12.dp), soft = true)
        T(value, style = McType.big.copy(fontSize = 56.sp), maxLines = 1)
        Muted(label, Modifier.padding(bottom = 6.dp), maxLines = 1)
        if (status != null) Pill(t(status.first), tone = status.second) else Muted(t(NOT_SHARED), style = McType.tiny)
    }
}

@Composable
internal fun ServiceTab(deps: AppDeps, car: CarSnapshot, today: LocalDate) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    val toast = LocalToast.current
    var adding by remember { mutableStateOf(false) }
    McCard(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val odometer = car.odometerKm?.let { "${t("Odometer")} ${fmt.dist(it)}" } ?: t("Odometer not shared by the car")
            CardTitle(t("Service reminders"), "$odometer - ${t("your own intervals")}", Modifier.weight(1f))
            McButton(t("Add reminder"), { adding = true }, icon = McIcon.PLUS, kind = ButtonKind.Primary)
        }
        Column(Modifier.padding(top = 14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (car.service.isEmpty()) Muted(t("No reminders yet."), style = McType.body)
            car.service.forEach { item -> ServiceRow(item, car.odometerKm, today) }
        }
    }
    if (adding) {
        var name by remember { mutableStateOf("") }
        var every by remember { mutableStateOf("10000") }
        val fallback = t("Cabin filter")
        val interval = every.trim().toIntOrNull()?.takeIf { it in 500..200_000 }
        McDialog(
            t("New service reminder"), { adding = false },
            listOf(
                DialogAction(t("Cancel")),
                DialogAction(t("Save"), ButtonKind.Primary, McIcon.CHECK, enabled = interval != null) {
                    if (interval != null) {
                        deps.car.addReminder(name.trim().ifEmpty { fallback }, interval)
                        toast(tr("Reminder added", lang))
                    }
                },
            ),
        ) {
            McField(name, { name = it }, Modifier.fillMaxWidth(), t("Name, for example Cabin filter"))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Muted(t("Every"), style = McType.body)
                McField(every, { every = it }, Modifier.width(420.dp), label = t("Every"), ltr = true, number = true)
                Muted(t("km"), style = McType.body)
            }
        }
    }
}

@Composable
private fun ServiceRow(item: ServiceItem, odometerKm: Double?, today: LocalDate) {
    val c = Mc.colors
    val fmt = LocalFmt.current
    val progress = serviceProgress(item.reminder, odometerKm, today)
    val tone = if (progress.dueSoon) Tone.Warn else Tone.Good
    val left = listOfNotNull(
        progress.kmLeft?.let { "${fmt.dist(it)} ${t("left")}" },
        progress.daysLeft?.let { days -> "$days ${t("days left")}" + progress.dueDate?.let { " - ${fmt.date(it, "d MMM yyyy")}" }.orEmpty() },
    ).firstOrNull() ?: t("Needs the odometer")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 130.dp).clip(RoundedCornerShape(26.dp)).background(c.surface2).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(McIcon.WRENCH, 84.dp, soft = true)
        Column(Modifier.weight(1f)) {
            T(item.name.get(LocalLang.current), style = McType.rowTitle, maxLines = 1)
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(16.dp).clip(RoundedCornerShape(10.dp)).background(c.bg)) {
                Box(Modifier.fillMaxWidth(progress.fraction).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(if (progress.dueSoon) c.warn else c.good))
            }
        }
        Pill(if (progress.dueSoon) t("Due soon") else t("On track"), tone = tone)
        T(left, Modifier.width(430.dp), style = McType.label, align = TextAlign.End, maxLines = 1)
    }
}
