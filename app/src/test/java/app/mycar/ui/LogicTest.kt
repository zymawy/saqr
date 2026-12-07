package app.mycar.ui

import app.mycar.cardata.FuelGrade
import app.mycar.cardata.ServiceReminder
import app.mycar.core.PinnedApps
import app.mycar.core.SceneStep
import app.mycar.data.TripEntity
import app.mycar.ui.data.ButtonPrefs
import app.mycar.ui.data.FAKE_APPS
import app.mycar.ui.data.FAKE_PINS
import app.mycar.ui.data.FAKE_SCENES
import app.mycar.ui.data.FAKE_SCREENS
import app.mycar.ui.data.FAKE_TRIPS
import app.mycar.ui.data.FakeSoundController
import app.mycar.ui.data.PinChange
import app.mycar.ui.data.SOUND_BLOCKED
import app.mycar.ui.data.Screens
import app.mycar.ui.data.ScreensState
import app.mycar.ui.data.Settings
import app.mycar.ui.data.ShowMethod
import app.mycar.ui.data.WHEEL_KEY_BLOCKED
import app.mycar.ui.data.fakeApp
import app.mycar.ui.data.fakeDeps
import app.mycar.ui.data.fakeSnapshot
import app.mycar.ui.data.isActive
import app.mycar.ui.data.serviceProgress
import app.mycar.ui.data.stepPrice
import app.mycar.ui.data.togglePin
import app.mycar.ui.screens.dash.idleLiters
import app.mycar.ui.screens.dash.isSteep
import app.mycar.ui.screens.dash.parseLiters
import app.mycar.ui.screens.dash.tripCost
import app.mycar.ui.screens.fingerprintGroups
import app.mycar.ui.screens.isDownloadUrl
import app.mycar.ui.screens.matchesQuery
import app.mycar.ui.screens.qrMatrix
import app.mycar.wiring.toTrip
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import app.mycar.ui.data.MAX_PINS
import app.mycar.ui.data.defaultPins
import app.mycar.ui.data.kidsScene
import app.mycar.ui.data.launcherRow
import app.mycar.ui.data.MAX_RECENTS
import app.mycar.ui.data.FakeScreenController
import app.mycar.ui.data.NEEDS_SHELL
import app.mycar.core.NoShell
import app.mycar.ui.movedMessage
import app.mycar.ui.movableApps
import app.mycar.core.GestureSendTargets
import app.mycar.core.SwipeDirection
import app.mycar.ui.i18n.Lang
import app.mycar.ui.runningRows
import app.mycar.ui.closable
import app.mycar.core.RunningApp
import app.mycar.core.ClosePolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LogicTest {
    private val today = LocalDate.of(2026, 11, 27)
    private val settings = Settings(pins = PinnedApps(FAKE_PINS))

    @Test
    fun `pins stay between four and six`() {
        val five = settings
        val six = assertIs<PinChange.Changed>(five.togglePin(fakeApp("vlc").component)).settings
        assertEquals(6, six.pins.ordered.size)
        assertSame(PinChange.TooMany, six.togglePin(fakeApp("files").component))
        val four = assertIs<PinChange.Changed>(five.togglePin(fakeApp("kids").component)).settings
        assertSame(PinChange.TooFew, four.togglePin(fakeApp("maps").component))
    }

    @Test
    fun `fuel price steps by one halala and never goes negative`() {
        assertEquals(BigDecimal("2.19"), settings.stepPrice(FuelGrade.OCTANE_91, up = true).prices[FuelGrade.OCTANE_91])
        val free = settings.copy(prices = mapOf(FuelGrade.OCTANE_91 to BigDecimal.ZERO))
        assertEquals(0, free.stepPrice(FuelGrade.OCTANE_91, up = false).prices.getValue(FuelGrade.OCTANE_91).signum())
    }

    @Test
    fun `system toggles and the hidden state start off`() {
        assertTrue(Settings().toggles.isEmpty())
        assertFalse(ButtonPrefs().hidden)
    }

    @Test
    fun `the notification can never be removed as a way back`() {
        val prefs = ButtonPrefs().withMethod(ShowMethod.NOTIFICATION, false).withMethod(ShowMethod.EDGE_SWIPE, false)
        assertTrue(ShowMethod.NOTIFICATION in prefs.showWith)
        assertFalse(ShowMethod.EDGE_SWIPE in prefs.showWith)
    }

    @Test
    fun `the wheel key cannot be chosen while it is blocked`() {
        val blocked = ButtonPrefs(wheelKeyBlockedReason = WHEEL_KEY_BLOCKED)
        assertFalse(ShowMethod.WHEEL_KEY in blocked.withMethod(ShowMethod.WHEEL_KEY, true).showWith)
        assertTrue(ShowMethod.WHEEL_KEY in ButtonPrefs().withMethod(ShowMethod.WHEEL_KEY, true).showWith)
    }

    @Test
    fun `moving an app takes it off its old screen and ends mirroring on the target`() {
        val start = ScreensState(FAKE_SCREENS, mapOf(Screens.MAIN to "a"), mirrored = setOf(Screens.ROOF))
        val moved = start.moved("a", Screens.ROOF)
        assertEquals(mapOf(Screens.ROOF to "a"), moved.appOn)
        assertTrue(moved.mirrored.isEmpty())
        assertEquals(Screens.ROOF, moved.screenOf("a"))
        assertNull(moved.screenOf("b"))
    }

    @Test
    fun `the Kids scene launches on the roof only and has no sound step`() {
        val kids = FAKE_SCENES.first { it.id == "kids" }.scene
        assertEquals(listOf(SceneStep.Launch(fakeApp("kids").component, Screens.ROOF)), kids.steps)
    }

    @Test
    fun `scenes run and report the blocked sound step once`() {
        val deps = fakeDeps()
        assertEquals(emptyList(), deps.scenes.activate("kids"))
        assertEquals(fakeApp("kids").id, deps.screens.state.value.appOn[Screens.ROOF])
        assertEquals(listOf(SOUND_BLOCKED), deps.scenes.activate("trip"))
        val trip = deps.scenes.scenes.value.first { it.id == "trip" }.scene
        assertTrue(trip.isActive(deps.screens.state.value, deps.sound.state.value))
        assertFalse(trip.isActive(ScreensState(FAKE_SCREENS), deps.sound.state.value))
    }

    @Test
    fun `saved scenes skip sound while blocked and can be deleted, built-in ones cannot`() {
        val deps = fakeDeps()
        deps.scenes.saveCurrent("Camp")
        val saved = deps.scenes.scenes.value.last()
        assertEquals("Camp", saved.scene.name)
        assertTrue(saved.scene.steps.none { it is SceneStep.Audio })
        deps.scenes.delete(saved.id)
        deps.scenes.delete("kids")
        assertEquals(listOf("kids", "trip"), deps.scenes.scenes.value.map { it.id })
    }

    @Test
    fun `blocked sound ignores changes`() {
        val sound = FakeSoundController()
        val before = sound.state.value
        sound.setVolume(Screens.MAIN, 30)
        assertEquals(before, sound.state.value)
    }

    @Test
    fun `service progress by distance and by date`() {
        val oil = serviceProgress(ServiceReminder(lastServiceOdometerKm = 30000.0, distanceIntervalKm = 10000.0), 38420.0, today)
        assertEquals(1580.0, oil.kmLeft)
        assertEquals(0.842f, oil.fraction, 0.001f)
        assertTrue(oil.dueSoon)
        val brake = serviceProgress(ServiceReminder(lastServiceDate = LocalDate.of(2026, 3, 14), dateInterval = Period.ofYears(1)), null, today)
        assertEquals(107L, brake.daysLeft)
        assertFalse(brake.dueSoon)
        val unknown = serviceProgress(ServiceReminder(lastServiceOdometerKm = 0.0, distanceIntervalKm = 5000.0), null, today)
        assertNull(unknown.kmLeft)
        assertEquals(0f, unknown.fraction)
    }

    @Test
    fun `trip fuel and cost follow the price setting`() {
        val trip = FAKE_TRIPS.first { it.id == "t4" }
        assertEquals(4.0, trip.fuelLiters)
        assertEquals(8.72, tripCost(trip, settings))
        assertNull(tripCost(trip.copy(litersPer100 = null), settings))
        assertEquals(1.1, idleLiters(40))
    }

    @Test
    fun `the car's real state has no health or off-road readings`() {
        val real = fakeSnapshot(shared = false)
        assertNull(real.health.outsideC)
        assertNull(real.health.tiresKpa.rearRight)
        assertNull(real.offRoad.pitchDeg)
        assertEquals(226.0, fakeSnapshot(shared = true).health.tiresKpa.rearRight)
    }

    @Test
    fun `search matches either language`() {
        assertTrue(matchesQuery("Quran Android", "القرآن الكريم", "قر"))
        assertTrue(matchesQuery("Quran Android", "القرآن الكريم", " QUR "))
        assertTrue(matchesQuery("VLC", "في إل سي", ""))
        assertFalse(matchesQuery("VLC", "في إل سي", "maps"))
        assertEquals(3, FAKE_APPS.count { !it.installed })
    }

    @Test
    fun `liters entry accepts a comma and rejects junk`() {
        assertEquals(53.3, parseLiters(" 53,3 "))
        listOf("", "abc", "0", "-4", "9999").forEach { assertNull(parseLiters(it), it) }
    }

    @Test
    fun `steep only past the limits, unknown angles are not steep`() {
        assertFalse(isSteep(8, -5))
        assertTrue(isSteep(22, 14))
        assertTrue(isSteep(0, -18))
        assertFalse(isSteep(null, null))
    }

    @Test
    fun `a stored trip becomes a row with only what is known`() {
        val trip = TripEntity(startedAtMs = 0, endedAtMs = 30 * 60_000L, distanceKm = 20.0, id = 7).toTrip(ZoneOffset.UTC)
        assertEquals("7", trip.id)
        assertEquals(LocalDate.of(1970, 1, 1), trip.date)
        assertEquals("00:00", trip.time)
        assertEquals(30, trip.minutes)
        assertEquals(40.0, trip.avgKmh)
        assertNull(trip.fuelLiters)
        assertNull(TripEntity(0, 0).toTrip(ZoneOffset.UTC).avgKmh)
    }

    @Test
    fun `only https links are accepted for download`() {
        assertTrue(isDownloadUrl(" https://example.org/app.apk "))
        listOf("https://", "http://example.org/app.apk", "example.org/app.apk", "https://example", "file:///sdcard/a.apk", "https://a.b/x y").forEach {
            assertFalse(isDownloadUrl(it), it)
        }
    }

    @Test
    fun `fingerprint is grouped for reading and the QR code encodes the upload address`() {
        assertEquals("9f2c41d0 7a6be5c3", fingerprintGroups("9f2c41d07a6be5c3"))
        val matrix = qrMatrix("http://192.168.43.1:8484/u/4f2a9c")
        assertTrue(matrix != null && matrix.width == matrix.height && matrix.width >= 21)
    }

    @Test
    fun `a fresh install pins the user's own apps, six at most, and never a system app`() {
        val pins = defaultPins(FAKE_APPS)
        assertTrue(pins.isNotEmpty() && pins.size <= MAX_PINS)
        assertEquals(FAKE_APPS.filter { it.installed && !it.system }.take(MAX_PINS).map { it.component }, pins)
        assertEquals(emptyList(), defaultPins(FAKE_APPS.filter { it.system }))
    }

    @Test
    fun `the default kids scene puts a video app on the roof only`() {
        val scene = kidsScene(FAKE_APPS)!!
        val step = scene.scene.steps.single() as SceneStep.Launch
        assertEquals(Screens.ROOF, step.screen)
        assertEquals(fakeApp("kids").component, step.app)
        assertEquals(null, kidsScene(emptyList()))
    }

    @Test
    fun `the launcher row is pins first, then recents that are not pinned, not system and still installed`() {
        val pins = listOf("maps", "anghami").map { fakeApp(it).component }
        fun pkg(id: String) = fakeApp(id).component.packageName
        // Pinned, twice the same, a system app, an uninstalled one and an unknown package are all left out.
        val recents = listOf(pkg("anghami"), pkg("vlc"), pkg("dvr"), pkg("weather"), pkg("vlc"), pkg("files"), pkg("quran"), pkg("kids"), "unknown.package")
        val row = launcherRow(pins, recents, FAKE_APPS)
        assertEquals(listOf("maps", "anghami", "vlc", "files", "quran").map { fakeApp(it).id }, row.map { it.id })
        assertEquals(2 + MAX_RECENTS, row.size)
        assertEquals(listOf("maps", "anghami").map { fakeApp(it).id }, launcherRow(pins, emptyList(), FAKE_APPS).map { it.id })
        assertEquals(1, launcherRow(emptyList(), recents, FAKE_APPS, maxRecents = 1).size)
        assertTrue(launcherRow(FAKE_APPS.map { it.component }, emptyList(), FAKE_APPS).size <= MAX_PINS)
    }

    @Test
    fun `an app counts as elsewhere only on a screen other than main, and a shell helper is what brings it over`() {
        val screens = FakeScreenController(canBringToMain = true)
        val maps = fakeApp("maps").id
        assertEquals(Screens.DRIVER_STRIP, screens.state.value.elsewhere(maps)?.id)
        assertEquals(null, screens.state.value.elsewhere(fakeApp("vlc").id))
        assertEquals(null, screens.bringToMain(maps))
        assertEquals(null, screens.state.value.elsewhere(maps))
        assertEquals(Screens.MAIN, screens.state.value.screenOf(maps))
        val plain = FakeScreenController()
        assertEquals(NEEDS_SHELL, plain.bringToMain(maps))
        assertEquals(Screens.DRIVER_STRIP, plain.state.value.screenOf(maps))
        assertFalse(NoShell.connected || NoShell.moveTask(1, 0) || NoShell.forceStop("app.example"))
    }

    @Test
    fun `a move says where the app went, and that it was restarted when it could not be moved live`() {
        val roof = FAKE_SCREENS.first { it.id == Screens.ROOF }
        assertEquals("VLC - moved to Roof", movedMessage("VLC", roof, live = true, Lang.EN))
        assertEquals("VLC - moved to Roof. Moved by restarting. Turn on Shizuku for a live move.", movedMessage("VLC", roof, live = false, Lang.EN))
    }

    @Test
    fun `the picker offers running apps first, then favourites and recents, never what is already there`() {
        val screens = FakeScreenController()
        screens.moveApp(fakeApp("vlc").id, Screens.REAR)
        val roof = FAKE_SCREENS.first { it.id == Screens.ROOF }
        val rear = FAKE_SCREENS.first { it.id == Screens.REAR }
        val pins = listOf("anghami", "maps").map { fakeApp(it).component }
        val recents = listOf(fakeApp("files").component.packageName)
        val forRoof = movableApps(roof, screens.state.value, pins, recents, FAKE_APPS).map { it.id }
        // Maps is on the driver strip and VLC on the rear: both running, so first. Then the other pin, then the recent app.
        assertEquals(setOf(fakeApp("maps").id, fakeApp("vlc").id), forRoof.take(2).toSet())
        assertEquals(listOf(fakeApp("anghami").id, fakeApp("files").id), forRoof.drop(2))
        assertFalse(fakeApp("vlc").id in movableApps(rear, screens.state.value, pins, recents, FAKE_APPS).map { it.id })
    }

    @Test
    fun `two-finger swipes go up to the driver strip, down to the roof, left to the rear and right back to main`() {
        val targets = GestureSendTargets()
        assertEquals(Screens.DRIVER_STRIP, targets.screenFor(SwipeDirection.UP))
        assertEquals(Screens.ROOF, targets.screenFor(SwipeDirection.DOWN))
        assertEquals(Screens.REAR, targets.screenFor(SwipeDirection.LEFT))
        assertEquals(Screens.MAIN, targets.screenFor(SwipeDirection.RIGHT))
    }

    @Test
    fun `running apps lists user apps by screen, greys the protected ones and leaves the system out`() {
        val running = listOf(
            RunningApp(fakeApp("vlc").component.packageName, Screens.ROOF.value, visible = true, system = false),
            RunningApp(fakeApp("maps").component.packageName, Screens.MAIN.value, visible = true, system = false),
            RunningApp(ClosePolicy.MICROG, Screens.MAIN.value, visible = false, system = false),
            RunningApp(ClosePolicy.SHIZUKU, Screens.MAIN.value, visible = false, system = false),
            RunningApp("com.autolink.launcher", Screens.MAIN.value, visible = true, system = true),
            RunningApp(ClosePolicy.SAQR, Screens.MAIN.value, visible = true, system = true),
            RunningApp("app.on.a.missing.display", 3, visible = true, system = false),
        )
        val rows = runningRows(running, FAKE_APPS, FAKE_SCREENS)
        // Main first, then the other screens; the car's launcher, Saqr and the display with no screen are not listed.
        assertEquals(listOf(ClosePolicy.MICROG, ClosePolicy.SHIZUKU, fakeApp("maps").component.packageName, fakeApp("vlc").component.packageName).toSet(), rows.map { it.packageName }.toSet())
        assertEquals(Screens.ROOF, rows.last().screen?.id)
        assertEquals("Closing it signs Google Maps out", rows.first { it.packageName == ClosePolicy.MICROG }.blocked)
        assertEquals("Saqr needs it to move and close apps", rows.first { it.packageName == ClosePolicy.SHIZUKU }.blocked)
        assertEquals(null, rows.first { it.packageName == fakeApp("vlc").component.packageName }.blocked)
        // Close all never touches the protected ones.
        assertEquals(setOf(fakeApp("maps").component.packageName, fakeApp("vlc").component.packageName), closable(rows).map { it.packageName }.toSet())
    }
}
