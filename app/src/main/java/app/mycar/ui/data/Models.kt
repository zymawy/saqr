package app.mycar.ui.data

import androidx.compose.ui.graphics.ImageBitmap
import app.mycar.cardata.DrivingCounts
import app.mycar.cardata.FuelGrade
import app.mycar.cardata.IdleTotals
import app.mycar.cardata.ServiceReminder
import app.mycar.cardata.ServiceReminders
import app.mycar.core.AppComponent
import app.mycar.core.Scene
import app.mycar.core.SceneStep
import app.mycar.core.ScreenId
import app.mycar.ui.components.McIcon
import app.mycar.ui.i18n.L10n
import app.mycar.ui.i18n.Lang
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** ponytail: icon is a glyph plus a colour. Swap for the package icon bitmap when PackageManager data lands. */
data class CarApp(
    val component: AppComponent,
    val name: L10n,
    val icon: McIcon,
    val color: Long,
    /** The package icon, when the app comes from the device. */
    val image: ImageBitmap? = null,
    val version: String = "",
    val sizeMb: Int = 0,
    val updateTo: String? = null,
    val source: String = "",
    val installed: Boolean = true,
    val system: Boolean = false,
) {
    val id: String get() = component.packageName
}

/** Display ids from docs/CAR_NOTES.md. */
object Screens {
    val MAIN = ScreenId(0)

    /** Behind the wheel: the left ~1300 px of display 2 is the usable map strip. */
    val DRIVER_STRIP = ScreenId(2)

    /** Display 3 is reported by Android but has no physical screen on this car, so the UI never lists it. */
    val NOT_FITTED = setOf(ScreenId(3))
    val REAR = ScreenId(4)
    val ROOF = ScreenId(5)
}

/** [viewOnly] marks a display without touch input: it can show an app, but is driven from Main or the wheel. */
data class CarScreen(val id: ScreenId, val label: String, val resolution: String, val viewOnly: Boolean = false)

data class ScreensState(
    val screens: List<CarScreen>,
    val appOn: Map<ScreenId, String> = emptyMap(),
    val mirrored: Set<ScreenId> = emptySet(),
) {
    fun screenOf(appId: String): ScreenId? = appOn.entries.firstOrNull { it.value == appId }?.key

    /** The other screen the app is showing on, or null when it is on Main or nowhere. */
    fun elsewhere(appId: String): CarScreen? = screenOf(appId)?.takeIf { it != Screens.MAIN }?.let { id -> screens.firstOrNull { it.id == id } }

    /** An app lives on one screen: moving removes it from the old one and ends mirroring on the target. */
    fun moved(appId: String, to: ScreenId): ScreensState =
        copy(appOn = appOn.filterValues { it != appId } + (to to appId), mirrored = mirrored - to)
}

enum class SpeakerZone(val short: String, val long: String, val icon: McIcon) {
    FRONT("Front", "Front speakers", McIcon.SPEAKER),
    REAR("Rear", "Rear speakers", McIcon.SPEAKER),
    ALL("All", "All speakers", McIcon.SPEAKER),
    HEADPHONES("Headphones", "Headphones", McIcon.HEADPHONES),
}

/** [blockedReason] is set when the car does not let apps route sound; controls then show disabled with it. */
data class SoundState(
    val blockedReason: String?,
    val zones: Map<ScreenId, SpeakerZone>,
    val volumes: Map<ScreenId, Int>,
)

data class SceneCard(val id: String, val scene: Scene, val name: L10n, val icon: McIcon, val builtin: Boolean)

/** A scene counts as active when every step it can run is already in place. Audio steps are skipped while blocked. */
fun Scene.isActive(screens: ScreensState, sound: SoundState): Boolean = steps.all { step ->
    when (step) {
        is SceneStep.Launch -> screens.appOn[step.screen] == step.app.packageName
        is SceneStep.Mirror -> (step.to in screens.mirrored) == step.on
        is SceneStep.Audio -> sound.blockedReason != null || sound.zones[step.screen]?.ordinal == step.zone
    }
}

/** Only the times and the distance are certain. Everything else is optional until the recorder provides it. */
data class Trip(
    val id: String,
    val date: LocalDate,
    val time: String,
    val minutes: Int,
    val km: Double?,
    val from: L10n? = null,
    val to: L10n? = null,
    val avgKmh: Double? = null,
    val maxKmh: Double? = null,
    val litersPer100: Double? = null,
    val idle: IdleTotals? = null,
    val style: DrivingCounts? = null,
    val climbM: Int? = null,
    /** Speed samples over the trip, km/h, evenly spaced. */
    val speedsKmh: List<Double> = emptyList(),
    /** Route as points in 0..1 of the map box. */
    val route: List<Pair<Float, Float>> = emptyList(),
) {
    /** Rounded to the 0.1 L shown, so cost equals shown litres times SAR/L. */
    val fuelLiters: Double? get() = if (km != null && litersPer100 != null) (km * litersPer100 / 10).roundToInt() / 10.0 else null
    val idleMinutes: Int? get() = idle?.let { (it.durationMs / 60_000).toInt() }

    /** Start and end place, or null when the trip has no named places. */
    fun name(lang: Lang): String? = if (from != null && to != null) "${from.get(lang)} - ${to.get(lang)}" else null
}

data class FillUp(
    val date: LocalDate,
    val station: L10n?,
    val grade: FuelGrade?,
    val liters: Double,
    val pricePerLiter: BigDecimal,
    val odometerKm: Double?,
) {
    val total: BigDecimal get() = pricePerLiter * liters.toBigDecimal()
}

data class TirePressures(val frontLeft: Double?, val frontRight: Double?, val rearLeft: Double?, val rearRight: Double?)

data class Warning(val severe: Boolean, val text: L10n, val age: L10n)

/** Every reading is nullable: the car may refuse a property, and the UI then shows "--". */
data class Health(
    val tiresKpa: TirePressures = TirePressures(null, null, null, null),
    val recommendedKpa: Double = 250.0,
    val coolantC: Double? = null,
    val battery12V: Double? = null,
    val outsideC: Double? = null,
    val fuelPct: Int? = null,
    val rangeKm: Double? = null,
    val warnings: List<Warning> = emptyList(),
)

data class OffRoad(
    val pitchDeg: Int? = null,
    val rollDeg: Int? = null,
    val altitudeM: Int? = null,
    val driveMode: String? = null,
    val diffLock: Boolean? = null,
    val heading: L10n? = null,
)

data class ServiceItem(val name: L10n, val reminder: ServiceReminder)

data class ChartPoint(val label: L10n, val value: Double)

data class CarSnapshot(
    val odometerKm: Double? = null,
    /** Distance over all recorded trips. Stands in for the odometer, which the car does not share. */
    val trackedKm: Double = 0.0,
    val health: Health = Health(),
    val offRoad: OffRoad = OffRoad(),
    val trips: List<Trip> = emptyList(),
    val fills: List<FillUp> = emptyList(),
    val service: List<ServiceItem> = emptyList(),
    val weekKm: List<ChartPoint> = emptyList(),
    val monthlyCostSar: List<ChartPoint> = emptyList(),
    val idleWeeksMin: List<ChartPoint> = emptyList(),
    val idleMonthMin: Int = 0,
    val avgLitersPer100: Double? = null,
    val tankLiters: Double? = null,
)

data class ServiceProgress(
    val fraction: Float,
    val dueSoon: Boolean,
    val kmLeft: Double?,
    val daysLeft: Long?,
    val dueDate: LocalDate?,
)

const val DUE_SOON_FRACTION = 0.8f

/** How far through its interval a reminder is. With both a distance and a date interval, the nearer one wins. */
fun serviceProgress(reminder: ServiceReminder, odometerKm: Double?, today: LocalDate): ServiceProgress {
    val due = ServiceReminders.nextDue(reminder, odometerKm, today)
    val interval = reminder.distanceIntervalKm
    val dueOdometer = due.odometerKm
    val kmLeft = if (dueOdometer != null && odometerKm != null) dueOdometer - odometerKm else null
    val kmFraction = if (kmLeft != null && interval != null) ((interval - kmLeft) / interval).toFloat() else null
    val last = reminder.lastServiceDate
    val dueDate = due.date
    val daysLeft = dueDate?.let { ChronoUnit.DAYS.between(today, it) }
    val dateFraction = if (last != null && dueDate != null && daysLeft != null) {
        val total = ChronoUnit.DAYS.between(last, dueDate).coerceAtLeast(1)
        (total - daysLeft).toFloat() / total
    } else {
        null
    }
    val fraction = listOfNotNull(kmFraction, dateFraction).maxOrNull()?.coerceIn(0f, 1f) ?: 0f
    return ServiceProgress(fraction, due.isDue || fraction >= DUE_SOON_FRACTION, kmLeft, daysLeft, dueDate)
}
