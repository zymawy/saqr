package app.mycar.ui.data

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import app.mycar.cardata.FuelGrade
import app.mycar.cardata.ServiceReminder
import app.mycar.core.ClosePolicy
import app.mycar.core.RunningApp
import app.mycar.ui.COULD_NOT_CLOSE
import app.mycar.ui.NEEDS_SHIZUKU_TO_CLOSE
import app.mycar.core.AppComponent
import app.mycar.core.PinnedApps
import app.mycar.core.SceneOutcome
import app.mycar.core.ScenePort
import app.mycar.core.ScreenId
import app.mycar.ui.i18n.L10n
import app.mycar.ui.menu.ButtonFace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.math.BigDecimal
import java.time.LocalDateTime

/* In-memory stand-ins for the ports, so every screen works before the real data lands. */

private const val FAKE_WORK_MS = 1400L

class FakeAppCatalog(initial: List<CarApp> = FAKE_APPS) : AppCatalog {
    override val apps = MutableStateFlow(initial)
    override fun refresh() = Unit

    fun setInstalled(appId: String, installed: Boolean, source: String? = null) = apps.update { list ->
        list.map { if (it.id == appId && !it.system) it.copy(installed = installed, source = source ?: it.source) else it }
    }
}

/** Walks the same states as the real installer, staging the next not-installed fake app. */
class FakeInstaller(private val catalog: FakeAppCatalog) : Installer {
    override val state = MutableStateFlow<InstallState>(InstallState.Idle)
    private var staged: Pair<CarApp, String>? = null

    override fun documentPickerIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/*")

    private suspend fun prepare(source: String, before: suspend () -> Unit = {}): Boolean {
        val next = catalog.apps.value.firstOrNull { !it.installed && !it.system }
        if (next == null) {
            state.value = InstallState.Failure(NOTHING_TO_INSTALL)
            return false
        }
        try {
            before()
            val bytes = next.sizeMb * BYTES_PER_MB
            state.value = InstallState.Progress(bytes / 2, bytes)
            delay(FAKE_WORK_MS)
            staged = next to source
            state.value = InstallState.Ready(ApkInfo(next.id, "${next.name.en}-${next.version}.apk", bytes, FAKE_SHA256))
            return true
        } catch (cancelled: CancellationException) {
            // Cancel pressed while fetching: back to idle, as the real installer does.
            state.value = InstallState.Idle
            throw cancelled
        }
    }

    override suspend fun prepareFromUri(uri: Uri): Boolean = prepare("USB")
    override suspend fun download(url: String): Boolean = prepare("URL")

    override suspend fun receiveFromPhone(): Boolean = prepare("Phone") {
        state.value = InstallState.WaitingForUpload("http://192.168.43.1:8484/u/4f2a9c")
        delay(FAKE_WORK_MS)
    }

    override suspend fun installPrepared(): Boolean {
        val (app, source) = staged ?: return false
        state.value = InstallState.Applying(uninstall = false)
        delay(FAKE_WORK_MS)
        catalog.setInstalled(app.id, true, source)
        staged = null
        state.value = InstallState.Success(app.id, uninstall = false)
        return true
    }

    override suspend fun uninstall(packageName: String): Boolean {
        catalog.setInstalled(packageName, false)
        state.value = InstallState.Success(packageName, uninstall = true)
        return true
    }

    override fun discard() {
        staged = null
        state.value = InstallState.Idle
    }
}

private const val BYTES_PER_MB = 1_048_576L
private const val FAKE_SHA256 = "9f2c41d07a6be5c3118e0a4d7f35b29c6e80d1f4a7b3c95e2d6f081a4c7b3e59"

class FakeScreenController(override val canBringToMain: Boolean = false) : ScreenController {
    override suspend fun sendApp(appId: String, to: ScreenId): String? = moveApp(appId, to)

    override fun bringToMain(appId: String): String? = if (canBringToMain) moveApp(appId, Screens.MAIN) else NEEDS_SHELL

    /** With the pretend helper on: what is on each screen, plus MicroG, which is always running and never closed. */
    override suspend fun runningApps(): List<RunningApp>? = if (!canBringToMain) null else
        state.value.appOn.map { (screen, id) -> RunningApp(id, screen.value, visible = true, system = false) } +
            RunningApp(ClosePolicy.MICROG, Screens.MAIN.value, visible = false, system = false)

    override suspend fun closeApp(packageName: String): String? {
        if (!canBringToMain) return NEEDS_SHIZUKU_TO_CLOSE
        if (ClosePolicy.block(packageName, system = false) != null) return COULD_NOT_CLOSE
        state.update { it.copy(appOn = it.appOn.filterValues { id -> id != packageName }) }
        return null
    }

    override val state = MutableStateFlow(
        ScreensState(FAKE_SCREENS, mapOf(Screens.DRIVER_STRIP to fakeApp("maps").id)),
    )

    override fun moveApp(appId: String, to: ScreenId): String? {
        state.update { it.moved(appId, to) }
        return null
    }

    override fun setMirror(screen: ScreenId, on: Boolean): String? {
        state.update { it.copy(mirrored = if (on) it.mirrored + screen else it.mirrored - screen) }
        return null
    }

    override suspend fun sendForegroundApp(to: ScreenId): String? {
        val front = state.value.appOn[Screens.MAIN] ?: return NO_FOREGROUND_APP
        return moveApp(front, to)
    }
}

class FakeSoundController(blockedReason: String? = SOUND_BLOCKED) : SoundController {
    override val state = MutableStateFlow(
        SoundState(
            blockedReason,
            zones = FAKE_SCREENS.associate { it.id to if (it.id == Screens.REAR) SpeakerZone.REAR else SpeakerZone.FRONT },
            volumes = mapOf(Screens.MAIN to 14, Screens.REAR to 10, Screens.ROOF to 12, Screens.DRIVER_STRIP to 8),
        ),
    )

    override fun setZone(screen: ScreenId, zone: SpeakerZone) {
        if (state.value.blockedReason == null) state.update { it.copy(zones = it.zones + (screen to zone)) }
    }

    override fun setVolume(screen: ScreenId, volume: Int) {
        if (state.value.blockedReason == null) state.update { it.copy(volumes = it.volumes + (screen to volume.coerceIn(0, MAX_VOLUME))) }
    }
}

const val MAX_VOLUME = 30

/** Port that drives the fake screens and sound, so scenes run through the real [SceneExecutor]. */
private class FakeScenePort(private val screens: FakeScreenController, private val sound: FakeSoundController) : ScenePort {
    override fun launch(app: AppComponent, screen: ScreenId): SceneOutcome {
        screens.moveApp(app.packageName, screen)
        return SceneOutcome.Success
    }

    override fun mirror(from: ScreenId, to: ScreenId, on: Boolean): SceneOutcome {
        screens.setMirror(to, on)
        return SceneOutcome.Success
    }

    override fun setAudio(screen: ScreenId, zone: Int): SceneOutcome {
        sound.state.value.blockedReason?.let { return SceneOutcome.Failure(it) }
        sound.setZone(screen, SpeakerZone.entries[zone])
        return SceneOutcome.Success
    }
}

class FakeCarData(shared: Boolean = false) : CarData {
    override fun now(): LocalDateTime = FAKE_NOW
    override val snapshot = MutableStateFlow(fakeSnapshot(shared))

    override fun logFill(liters: Double, grade: FuelGrade, pricePerLiter: BigDecimal) = snapshot.update {
        val fill = FillUp(FAKE_NOW.toLocalDate(), L10n("Logged by you", "سجّلتها أنت"), grade, liters, pricePerLiter, it.odometerKm)
        it.copy(fills = listOf(fill) + it.fills)
    }

    override fun addReminder(name: String, everyKm: Int) = snapshot.update {
        val reminder = ServiceReminder(lastServiceOdometerKm = it.odometerKm ?: it.trackedKm, distanceIntervalKm = everyKm.toDouble())
        it.copy(service = it.service + ServiceItem(L10n(name), reminder))
    }

    override suspend fun exportTripsCsv(): String? = "trips.csv"
}

class FakeSettingsStore(initial: Settings = Settings(pins = PinnedApps(FAKE_PINS))) : SettingsStore {
    override val settings = MutableStateFlow(initial)
    override fun update(transform: (Settings) -> Settings) = settings.update(transform)
}

class FakeFloatingButton(initial: ButtonPrefs = ButtonPrefs(wheelKeyBlockedReason = WHEEL_KEY_BLOCKED)) : FloatingButtonPort {
    override val state = MutableStateFlow(initial)
    override val image = MutableStateFlow<ImageBitmap?>(null)

    override suspend fun setImage(uri: Uri?): String? {
        image.value = if (uri == null) null else ImageBitmap(1, 1)
        if (uri != null) state.update { it.copy(face = ButtonFace.PHOTO) }
        return null
    }

    override fun hide() = state.update { it.copy(hidden = true) }
    override fun show() = state.update { it.copy(hidden = false) }
    override fun update(transform: (ButtonPrefs) -> ButtonPrefs) = state.update(transform)

    override fun setOverApps(on: Boolean): String? {
        state.update { it.copy(overApps = on) }
        return null
    }
}

class FakeSystemNav(enabled: Boolean = false) : SystemNav {
    override val accessibilityEnabled = MutableStateFlow(enabled)
    override val gestureNote = MutableStateFlow<String?>(GESTURE_UNSUPPORTED)
    override val recentPackages = MutableStateFlow(listOf("vlc", "maps", "files").map { fakeApp(it).component.packageName })
    override fun refresh() = Unit
    override fun perform(action: NavAction): String? = if (accessibilityEnabled.value) null else NEEDS_SETUP

    override fun openSetup(): String? {
        accessibilityEnabled.value = true
        return null
    }
}

fun fakeDeps(screens: FakeScreenController = FakeScreenController()): AppDeps {
    val sound = FakeSoundController()
    val apps = FakeAppCatalog()
    return AppDeps(
        apps = apps,
        installer = FakeInstaller(apps),
        screens = screens,
        sound = sound,
        scenes = PortSceneController(
            FakeScenePort(screens, sound),
            current = { currentSteps(screens.state.value, sound.state.value, FAKE_APPS) },
            initial = FAKE_SCENES,
        ),
        car = FakeCarData(),
        settings = FakeSettingsStore(),
        button = FakeFloatingButton(),
        systemNav = FakeSystemNav(),
    )
}
