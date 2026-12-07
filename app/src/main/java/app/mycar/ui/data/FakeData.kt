package app.mycar.ui.data

import app.mycar.cardata.DrivingCounts
import app.mycar.cardata.FuelGrade
import app.mycar.cardata.IdleTotals
import app.mycar.cardata.ServiceReminder
import app.mycar.core.AppComponent
import app.mycar.core.Scene
import app.mycar.core.SceneStep
import app.mycar.ui.components.McIcon
import app.mycar.ui.i18n.L10n
import app.mycar.ui.i18n.k
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* Fake data from the mockup. Realistic for a Jetour G700 in Saudi Arabia: SAR, km, 91/95 fuel. */

val FAKE_NOW: LocalDateTime = LocalDateTime.of(2026, 11, 27, 17, 58)
private val TODAY: LocalDate = FAKE_NOW.toLocalDate()

private fun app(
    id: String, en: String, ar: String, icon: McIcon, color: Long, version: String = "", mb: Int = 0,
    update: String? = null, source: String = "", installed: Boolean = true, system: Boolean = false,
) = CarApp(
    AppComponent("fake.$id", "fake.$id.Main"), L10n(en, ar), icon, color,
    version = version, sizeMb = mb, updateTo = update, source = source, installed = installed, system = system,
)

val FAKE_APPS: List<CarApp> = listOf(
    app("maps", "Organic Maps", "أورجانيك مابس", McIcon.MAP, 0xFF2F9E6A, "2025.10.14", 96, null, k("F-Droid")),
    app("newpipe", "NewPipe", "نيو بايب", McIcon.PLAY, 0xFFD9483B, "0.27.6", 34, "0.28.0", k("GitHub")),
    app("anghami", "Anghami", "أنغامي", McIcon.MUSIC, 0xFF8A4FFF, "7.0.69", 88, null, k("USB")),
    app("vlc", "VLC", "في إل سي", McIcon.TV, 0xFFF08A1C, "3.6.5", 42, null, "USB"),
    app("quran", "Quran Android", "القرآن الكريم", McIcon.BOOK, 0xFF1F8A70, "3.2.1", 57, "3.3.0", "F-Droid"),
    app("kids", "Kids TV", "تلفزيون الأطفال", McIcon.SMILE, 0xFFF2B01E, "2.4.0", 71, "2.5.1", k("Phone")),
    app("files", "Files", "الملفات", McIcon.FOLDER, 0xFF4C7BD9, "1.7.4", 12, null, "GitHub"),
    app("browser", "Browser", "المتصفح", McIcon.GLOBE, 0xFF3A8FD6, "124.0", 118, null, k("URL")),
    app("prayer", "Prayer Times", "مواقيت الصلاة", McIcon.MOON, 0xFF5A4FCF, "5.1.2", 29, null, "Phone"),
    app("weather", "Weather", "الطقس", McIcon.CLOUD, 0xFF2C9FD1, "1.9.0", 24, null, "USB", installed = false),
    app("pods", "Podcasts", "البودكاست", McIcon.HEADPHONES, 0xFFB04FB8, "2.0.3", 31, null, "USB", installed = false),
    app("cal", "Calendar", "التقويم", McIcon.CAL, 0xFFE0574F, "1.4.1", 18, null, "USB", installed = false),
    app("dvr", "Dashcam", "كاميرا الطريق", McIcon.CAMERA, 0xFF5B6575, system = true),
    app("cam360", "Surround View", "الكاميرا المحيطية", McIcon.ORBIT, 0xFF5B6575, system = true),
)

fun fakeApp(id: String): CarApp = FAKE_APPS.first { it.id == "fake.$id" }

val FAKE_PINS = listOf("maps", "newpipe", "anghami", "quran", "kids").map { fakeApp(it).component }

val FAKE_SCREENS = listOf(
    CarScreen(Screens.MAIN, k("Main"), "2560x1440"),
    CarScreen(Screens.REAR, k("Rear"), "1920x480"),
    CarScreen(Screens.ROOF, k("Roof"), "2880x1620"),
    CarScreen(Screens.DRIVER_STRIP, k("Driver strip"), "1300x284", viewOnly = true),
)

/** From docs/CAR_NOTES.md: CarAudioService runs in legacy mode with no audio zones. */
val SOUND_BLOCKED = k("The car does not let apps choose speakers per screen (no audio zones).")
val WHEEL_KEY_BLOCKED = k("Turn on the accessibility service first.")
val NOTHING_TO_INSTALL = k("Nothing new to install")
val NEEDS_SHELL = k("To use it here, close it on that screen first.")
val NO_FOREGROUND_APP = k("There is no app to send from the main display.")
val GESTURE_UNSUPPORTED = k("Gesture not supported by this car.")
val NEEDS_SETUP = k("Turn on Saqr in the accessibility setup to use Back and Home in other apps")

val FAKE_SCENES = listOf(
    SceneCard(
        "kids",
        // The kids app on the roof screen only. No sound step: the car has no audio zones.
        Scene("Kids", listOf(SceneStep.Launch(fakeApp("kids").component, Screens.ROOF))),
        L10n("Kids", "الأطفال"), McIcon.SMILE, builtin = true,
    ),
    SceneCard(
        "trip",
        Scene(
            "Trip",
            listOf(
                SceneStep.Launch(fakeApp("maps").component, Screens.DRIVER_STRIP),
                SceneStep.Launch(fakeApp("anghami").component, Screens.MAIN),
                SceneStep.Audio(Screens.MAIN, SpeakerZone.FRONT.ordinal),
            ),
        ),
        L10n("Trip", "رحلة"), McIcon.ROUTE, builtin = true,
    ),
)

/** Deterministic pseudo random from a string seed, same generator as the mockup charts. */
private fun rng(seed: String): () -> Double {
    var s = 0L
    for (ch in seed) s = (s * 31 + ch.code) and 0xFFFFFFFFL
    return {
        s = (s * 1664525 + 1013904223) and 0xFFFFFFFFL
        s / 4294967296.0
    }
}

private fun speeds(id: String, avg: Double, top: Double): List<Double> {
    val r = rng(id + "s")
    var p = 0.0
    val raw = MutableList(60) {
        p = p * 0.7 + (r() - 0.35) * 0.9
        max(0.0, avg * 1.1 + p * top * 0.5)
    }
    raw[0] = 0.0
    raw[59] = 0.0
    raw[1] = avg * 0.4
    val peak = raw.max()
    return raw.map { min(top, it / peak * top) }
}

private fun route(id: String): List<Pair<Float, Float>> {
    val r = rng(id + "r")
    var x = 90.0
    var y = 160.0
    val points = mutableListOf(x to y)
    repeat(9) {
        x += 70 + r() * 50
        y = (y + (r() - 0.5) * 100).coerceIn(40.0, 170.0)
        points += x to y
    }
    return points.map { (px, py) -> (px / 1000).toFloat() to (py / 220).toFloat() }
}

private val MALQA = L10n("Home", "المنزل")
private val Office = L10n("Office", "المكتب")
private val RIYADH_PARK = L10n("Mall", "المول")

private fun trip(
    id: String, daysAgo: Long, time: String, from: L10n, to: L10n, km: Double, min: Int, avg: Int, top: Int,
    cons: Double, idleMin: Int, accel: Int, brake: Int, climb: Int,
) = Trip(
    id, TODAY.minusDays(daysAgo), time, min, km, from, to, avg.toDouble(), top.toDouble(), cons,
    // 1.7 L/h idling with the A/C on.
    IdleTotals(idleMin * 60_000L, (idleMin * 0.28).roundToInt() / 10.0),
    DrivingCounts(accel, brake), climb, speeds(id, avg.toDouble(), top.toDouble()), route(id),
)

val FAKE_TRIPS = listOf(
    trip("t4", 0, "17:02", MALQA, L10n("Boulevard", "البوليفارد"), 31.5, 44, 43, 112, 12.8, 3, 1, 1, 38),
    trip("t3", 0, "15:40", RIYADH_PARK, MALQA, 18.4, 29, 38, 96, 14.6, 5, 0, 2, 12),
    trip("t2", 0, "12:10", Office, RIYADH_PARK, 11.8, 21, 34, 92, 14.9, 3, 0, 1, 6),
    trip("t1", 0, "07:35", MALQA, Office, 24.6, 38, 39, 118, 13.1, 4, 1, 2, 14),
    trip("t0", 1, "16:20", MALQA, L10n("Desert camp (off-road)", "مخيم البر (برّي)"), 78.2, 96, 49, 124, 18.4, 7, 4, 3, 126),
    trip("s5", 1, "07:40", MALQA, Office, 25.1, 41, 37, 110, 13.4, 6, 0, 1, 15),
    trip("s6", 2, "18:05", L10n("Downtown", "وسط المدينة"), MALQA, 17.3, 33, 31, 88, 15.2, 8, 1, 3, 9),
    trip("s7", 2, "07:38", MALQA, Office, 24.9, 36, 41, 121, 12.9, 3, 0, 1, 13),
)

private fun fill(month: Int, day: Int, en: String, ar: String, grade: FuelGrade, liters: Double, price: String, odo: Double) =
    FillUp(LocalDate.of(2026, month, day), L10n(en, ar), grade, liters, BigDecimal(price), odo)

val FAKE_FILLS = listOf(
    fill(11, 24, "Station A", "المحطة أ", FuelGrade.OCTANE_91, 61.4, "2.18", 37938.0),
    fill(11, 17, "Petromin - Downtown", "بترومين - وسط المدينة", FuelGrade.OCTANE_91, 58.9, "2.18", 37506.0),
    fill(11, 9, "Aldrees - King Fahd Rd", "الدريس - طريق الملك فهد", FuelGrade.OCTANE_95, 49.7, "2.33", 37091.0),
    fill(11, 1, "Aramco - Hittin", "أرامكو - حطين", FuelGrade.OCTANE_91, 63.2, "2.18", 36741.0),
    fill(10, 23, "Station B", "المحطة ب", FuelGrade.OCTANE_91, 60.1, "2.18", 36296.0),
)

private fun everyKm(en: String, ar: String, every: Double, last: Double) =
    ServiceItem(L10n(en, ar), ServiceReminder(lastServiceOdometerKm = last, distanceIntervalKm = every))

private fun yearly(en: String, ar: String, due: LocalDate) =
    ServiceItem(L10n(en, ar), ServiceReminder(lastServiceDate = due.minusYears(1), dateInterval = Period.ofYears(1)))

val FAKE_SERVICE = listOf(
    everyKm("Engine oil and filter", "زيت المحرك والفلتر", 10000.0, 30000.0),
    everyKm("Tire rotation", "تبديل مواضع الإطارات", 10000.0, 33000.0),
    everyKm("Air filter", "فلتر الهواء", 20000.0, 24000.0),
    yearly("Brake fluid", "زيت الفرامل", LocalDate.of(2027, 3, 14)),
    yearly("Periodic inspection (Fahs)", "الفحص الدوري", LocalDate.of(2027, 2, 2)),
)

/** Readings the mockup shows. The real car shares none of them with apps yet, see [fakeSnapshot]. */
val FAKE_HEALTH = Health(
    tiresKpa = TirePressures(250.0, 252.0, 246.0, 226.0),
    coolantC = 91.0, battery12V = 12.7, outsideC = 38.0, fuelPct = 80, rangeKm = 406.0,
    warnings = listOf(
        Warning(true, L10n("Rear right tire pressure low", "ضغط الإطار الخلفي الأيمن منخفض"), L10n("2 days ago", "قبل يومين")),
        Warning(false, L10n("Washer fluid reminder cleared", "تم إلغاء تذكير ماء الزجاج"), L10n("9 days ago", "قبل 9 أيام")),
        Warning(false, L10n("Service reminder: oil in 1,600 km", "تذكير الصيانة: الزيت بعد 1,600 كم"), L10n("12 days ago", "قبل 12 يومًا")),
    ),
)

val FAKE_OFFROAD = OffRoad(pitchDeg = 8, rollDeg = -5, altitudeM = 612, driveMode = "4H", diffLock = false, heading = L10n("47° NE", "47° شمال شرق"))

private fun points(vararg pairs: Pair<L10n, Double>) = pairs.map { ChartPoint(it.first, it.second) }

/**
 * [shared] false matches the car today (docs/CAR_NOTES.md): only speed and gear are readable, so
 * health and off-road readings are missing. True fills them in to show the mockup's full cards.
 */
fun fakeSnapshot(shared: Boolean): CarSnapshot {
    val todayKm = FAKE_TRIPS.filter { it.date == TODAY }.sumOf { it.km ?: 0.0 }
    val monthCost = FAKE_FILLS.filter { it.date.month == TODAY.month }.sumOf { it.total }.toDouble()
    return CarSnapshot(
        odometerKm = 38420.0,
        health = if (shared) FAKE_HEALTH else Health(),
        offRoad = if (shared) FAKE_OFFROAD else OffRoad(),
        trips = FAKE_TRIPS,
        fills = FAKE_FILLS,
        service = FAKE_SERVICE,
        weekKm = points(
            L10n("Sat", "السبت") to 62.0, L10n("Sun", "الأحد") to 48.0, L10n("Mon", "الاثنين") to 71.0, L10n("Tue", "الثلاثاء") to 55.0,
            L10n("Wed", "الأربعاء") to 42.0, L10n("Thu", "الخميس") to 103.0, L10n("Fri", "الجمعة") to todayKm,
        ),
        monthlyCostSar = points(
            L10n("Jun", "يونيو") to 612.0, L10n("Jul", "يوليو") to 584.0, L10n("Aug", "أغسطس") to 655.0,
            L10n("Sep", "سبتمبر") to 701.0, L10n("Oct", "أكتوبر") to 566.0, L10n("Nov", "نوفمبر") to monthCost,
        ),
        idleWeeksMin = points(
            L10n("Week 1", "الأسبوع 1") to 88.0, L10n("Week 2", "الأسبوع 2") to 102.0,
            L10n("Week 3", "الأسبوع 3") to 94.0, L10n("Week 4", "الأسبوع 4") to 88.0,
        ),
        idleMonthMin = 372,
        avgLitersPer100 = 14.2,
        tankLiters = 72.0,
    )
}
