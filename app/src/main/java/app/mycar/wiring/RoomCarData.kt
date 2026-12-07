package app.mycar.wiring

import android.content.Context
import app.mycar.cardata.FuelGrade
import app.mycar.cardata.ServiceReminder
import app.mycar.data.CsvExporter
import app.mycar.data.MyCarDatabase
import app.mycar.data.TripEntity
import app.mycar.data.loggedFuelFill
import app.mycar.data.toEntity
import app.mycar.data.toReminder
import app.mycar.ui.data.CarData
import app.mycar.ui.data.CarSnapshot
import app.mycar.ui.data.ChartPoint
import app.mycar.ui.data.FillUp
import app.mycar.ui.data.ServiceItem
import app.mycar.ui.data.Trip
import app.mycar.ui.i18n.L10n
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MS_PER_MIN = 60_000L
private const val EXPORT_FILE = "saqr-export.csv"
private val ARABIC: Locale = Locale.forLanguageTag("ar")

private fun label(pattern: String, date: LocalDate) =
    L10n(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH).format(date), DateTimeFormatter.ofPattern(pattern, ARABIC).format(date))

internal fun TripEntity.toTrip(zone: ZoneId): Trip {
    val start = Instant.ofEpochMilli(startedAtMs).atZone(zone)
    val minutes = ((endedAtMs - startedAtMs) / MS_PER_MIN).toInt().coerceAtLeast(0)
    val km = distanceKm
    return Trip(
        id = id.toString(),
        date = start.toLocalDate(),
        time = DateTimeFormatter.ofPattern("HH:mm", Locale.US).format(start),
        minutes = minutes,
        km = km,
        avgKmh = if (km != null && minutes > 0) km / (minutes / 60.0) else null,
    )
}

/**
 * Dashboard data from the Room database. The car shares no health or off-road readings, so those
 * stay empty and their cards show "not shared". Trips appear once the recorder writes them.
 */
class RoomCarData(private val context: Context, private val scope: CoroutineScope, private val zone: ZoneId = ZoneId.systemDefault()) : CarData {
    private val db = MyCarDatabase.open(context)
    override val snapshot = MutableStateFlow(CarSnapshot())

    init {
        reload()
    }

    override fun now(): LocalDateTime = LocalDateTime.now(zone)

    fun reload() {
        scope.launch { snapshot.value = withContext(Dispatchers.IO) { load() } }
    }

    private suspend fun load(): CarSnapshot {
        val today = LocalDate.now(zone)
        val trips = db.trips().all().map { it.toTrip(zone) }.sortedWith(compareByDescending<Trip> { it.date }.thenByDescending { it.time })
        val fills = db.fuelFills().all().map { fill ->
            val date = Instant.ofEpochMilli(fill.timestampMs).atZone(zone).toLocalDate()
            FillUp(date, null, null, fill.addedLiters, fill.pricePerLiterDecimal?.toBigDecimalOrNull() ?: BigDecimal.ZERO, null)
        }.sortedByDescending { it.date }
        val idle = db.idleSessions().all()
        fun idleMinutes(from: LocalDate, until: LocalDate) = idle.filter {
            val day = Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate()
            !day.isBefore(from) && day.isBefore(until)
        }.sumOf { it.durationMs } / MS_PER_MIN
        val month = YearMonth.from(today)
        return CarSnapshot(
            trackedKm = trips.sumOf { it.km ?: 0.0 },
            trips = trips,
            fills = fills,
            service = db.serviceItems().all().map { ServiceItem(L10n(it.name), it.toReminder()) },
            weekKm = (6L downTo 0L).map { back ->
                val day = today.minusDays(back)
                ChartPoint(label("EEE", day), trips.filter { it.date == day }.sumOf { it.km ?: 0.0 })
            },
            monthlyCostSar = (5L downTo 0L).map { back ->
                val m = month.minusMonths(back)
                ChartPoint(label("MMM", m.atDay(1)), fills.filter { YearMonth.from(it.date) == m }.sumOf { it.total }.toDouble())
            },
            idleWeeksMin = (0 until 4).map { week ->
                val from = month.atDay(1).plusWeeks(week.toLong())
                val until = if (week == 3) month.plusMonths(1).atDay(1) else from.plusWeeks(1)
                ChartPoint(L10n("Week ${week + 1}", "الأسبوع ${week + 1}"), idleMinutes(from, until).toDouble())
            },
            idleMonthMin = idleMinutes(month.atDay(1), month.plusMonths(1).atDay(1)).toInt(),
        )
    }

    /** ponytail: the fill table has no grade column yet, so the grade is not stored. Add it with the next schema version. */
    override fun logFill(liters: Double, grade: FuelGrade, pricePerLiter: BigDecimal) {
        scope.launch {
            withContext(Dispatchers.IO) { db.fuelFills().insert(loggedFuelFill(System.currentTimeMillis(), liters, pricePerLiter)) }
            reload()
        }
    }

    override fun addReminder(name: String, everyKm: Int) {
        val reminder = ServiceReminder(lastServiceOdometerKm = snapshot.value.trackedKm, distanceIntervalKm = everyKm.toDouble())
        scope.launch {
            withContext(Dispatchers.IO) { db.serviceItems().insert(reminder.toEntity(name)) }
            reload()
        }
    }

    /** Writes everything recorded into one CSV in the app's files folder. */
    override suspend fun exportTripsCsv(): String? = withContext(Dispatchers.IO) {
        val csv = CsvExporter.export(db.trips().all(), db.fuelFills().all(), db.idleSessions().all(), db.serviceItems().all())
        val folder = context.getExternalFilesDir(null) ?: context.filesDir
        try {
            File(folder, EXPORT_FILE).apply { writeText(csv) }.path
        } catch (_: IOException) {
            null
        }
    }
}
