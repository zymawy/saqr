package app.mycar.ui.data

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import app.mycar.cardata.FuelGrade
import app.mycar.core.RunningApp
import app.mycar.core.LongBarRegion
import app.mycar.core.ScreenId
import app.mycar.platform.WheelButtonControls
import app.mycar.platform.shell.ShizukuControls
import kotlinx.coroutines.flow.StateFlow
import java.math.BigDecimal
import java.time.LocalDateTime

/*
 * What the screens need from the rest of the app. The UI ships with the fakes in Fakes.kt;
 * the screens/sound/apps and car-data workers plug their real implementations in here.
 */

interface AppCatalog {
    /** Every known app. In the fakes, not-installed entries stand for APKs waiting to be installed. */
    val apps: StateFlow<List<CarApp>>

    /** Re-reads the installed apps, for example after an install or uninstall finished. */
    fun refresh()
}

/** Details of a staged APK. The SHA-256 is shown before the user confirms the install. */
data class ApkInfo(val packageName: String, val fileName: String, val byteCount: Long, val sha256: String)

sealed interface InstallState {
    data object Idle : InstallState
    data class Progress(val bytes: Long, val totalBytes: Long?) : InstallState

    /** Listening for the phone. [url] is what the QR code carries. */
    data class WaitingForUpload(val url: String) : InstallState
    data class Ready(val apk: ApkInfo) : InstallState
    data class Applying(val uninstall: Boolean) : InstallState

    /** Android wants the user to confirm on its own screen. Install is retried afterwards when [retry] is set. */
    data class NeedsUser(val intent: Intent, val retry: Boolean) : InstallState
    data class Success(val packageName: String, val uninstall: Boolean) : InstallState
    data class Failure(val reason: String) : InstallState
}

/** Stages an APK from a file, a URL or the phone, then installs it after the user has seen its fingerprint. */
interface Installer {
    val state: StateFlow<InstallState>

    /** Opens the system file picker; a USB stick shows up there. */
    fun documentPickerIntent(): Intent
    suspend fun prepareFromUri(uri: Uri): Boolean
    suspend fun download(url: String): Boolean
    suspend fun receiveFromPhone(): Boolean
    suspend fun installPrepared(): Boolean
    suspend fun uninstall(packageName: String): Boolean

    /** Drops the staged APK and returns to idle. */
    fun discard()
}

interface ScreenController {
    val state: StateFlow<ScreensState>

    /** Both return null on success, or the reason the car refused. */
    fun moveApp(appId: String, to: ScreenId): String?
    fun setMirror(screen: ScreenId, on: Boolean): String?

    /** Moves whatever app is in front on the main screen to [to]. Null on success, or the reason. */
    suspend fun sendForegroundApp(to: ScreenId): String?

    /**
     * Moves an app to a screen and keeps it running where a shell helper is connected; otherwise, or when
     * the app is not running, starts it there. Slow: call it off the main thread. Null on success, or the reason.
     */
    suspend fun sendApp(appId: String, to: ScreenId): String?

    /** Every app with a task on one of the screens, or null when that cannot be listed (no shell helper). */
    suspend fun runningApps(): List<RunningApp>?

    /** Really closes the app, wherever it is showing. Null on success, or the reason it is still open. */
    suspend fun closeApp(packageName: String): String?

    /** True when running apps can be moved between screens as they are. It takes a shell helper. */
    val canBringToMain: Boolean

    /** Pulls an app that is showing on another screen over to Main. Null on success, or the reason. */
    fun bringToMain(appId: String): String?
}

interface SoundController {
    val state: StateFlow<SoundState>
    fun setZone(screen: ScreenId, zone: SpeakerZone)
    fun setVolume(screen: ScreenId, volume: Int)
}

interface SceneController {
    val scenes: StateFlow<List<SceneCard>>

    /** Runs the scene and returns the reasons of the steps that failed. Empty means all of it ran. */
    fun activate(sceneId: String): List<String>

    /** Saves what is on each screen, and where sound plays, as a new scene. */
    fun saveCurrent(name: String)
    fun delete(sceneId: String)
}

interface CarData {
    fun now(): LocalDateTime
    val snapshot: StateFlow<CarSnapshot>

    /** The car does not share its fuel level, so the driver logs each fill-up by hand. */
    fun logFill(liters: Double, grade: FuelGrade, pricePerLiter: BigDecimal)
    fun addReminder(name: String, everyKm: Int)

    /** Returns where the file was written, or null when it could not be. */
    suspend fun exportTripsCsv(): String?
}

interface SettingsStore {
    val settings: StateFlow<Settings>
    fun update(transform: (Settings) -> Settings)
}

/** Floating button state. The real one sits on the overlay windows; the UI only reads and requests. */
interface FloatingButtonPort {
    val state: StateFlow<ButtonPrefs>

    /** The user's own button picture, or null for the Saqr mark. */
    val image: StateFlow<ImageBitmap?>

    /** Uses the centre of the picked image as the button, or the Saqr mark again with null. Returns the reason on failure. */
    suspend fun setImage(uri: Uri?): String?
    fun hide()
    fun show()
    fun update(transform: (ButtonPrefs) -> ButtonPrefs)

    /** Shows the button over other apps too. Returns null on success, or what the user must allow first. */
    fun setOverApps(on: Boolean): String?
}

enum class NavAction { BACK, HOME }

/** Global Back/Home run through the AccessibilityService, which the user enables in a setup step. */
interface SystemNav {
    val accessibilityEnabled: StateFlow<Boolean>

    /** Why the two-finger send gesture is not working, or null when it is. Shown on the send sheet. */
    val gestureNote: StateFlow<String?>

    /** Packages recently in front on the main screen, newest first. Empty until the service has seen some. */
    val recentPackages: StateFlow<List<String>>

    /** Re-reads whether the service is on, for example after the user returns from setup. */
    fun refresh()

    /** Both return null on success, or the reason it did not work. */
    fun perform(action: NavAction): String?
    fun openSetup(): String?
}

class AppDeps(
    val apps: AppCatalog,
    val installer: Installer,
    val screens: ScreenController,
    val sound: SoundController,
    val scenes: SceneController,
    val car: CarData,
    val settings: SettingsStore,
    val button: FloatingButtonPort,
    val systemNav: SystemNav,
    val shizuku: ShizukuControls? = null,
    val previewLongBar: ((LongBarRegion?) -> Unit)? = null,
    val media: MediaControls? = null,
    val wheelButtons: WheelButtonControls? = null,
)
