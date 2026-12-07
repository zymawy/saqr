package app.mycar.platform

import android.content.Context
import android.os.Binder
import android.provider.Settings
import app.mycar.core.AppComponent
import app.mycar.core.LongBarLayout
import app.mycar.core.SceneOutcome
import app.mycar.platform.shell.ShizukuShellPort
import app.mycar.ui.i18n.k
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal val STRIP_NEEDS_SHIZUKU = k("The driver strip needs Shizuku for apps.")
internal val STRIP_NEEDS_OVERLAY = k("Allow Saqr to draw over other apps to use the driver strip.")
internal val STRIP_WINDOW_UNAVAILABLE = k("The middle of the driver strip is unavailable.")
internal val STRIP_DISPLAY_REFUSED = k("The car refused the driver strip virtual display.")
internal val STRIP_MOVE_FAILED = k("Could not move an app to the middle of the driver strip.")
internal val STRIP_RESIZE_FAILED = k("Could not resize the app on the driver strip.")
internal val STRIP_MIRROR_UNAVAILABLE = k("Mirroring to the driver strip is unavailable.")
internal val STRIP_WIDGET_FALLBACK = k("This car puts its widgets above the app strip. Car info is hidden while the app is visible.")

/** Shared by the launcher, cabin and shell gestures. Window operations stay on the main thread. */
internal class MiddleStrip(
    private val context: Context,
    private val shell: ShizukuShellPort,
    private val scope: CoroutineScope,
    private var layout: LongBarLayout,
    private val showMessage: (String) -> Unit,
) {
    private val mutex = Mutex()
    private val currentPackage = MutableStateFlow<String?>(null)
    val packageOnStrip = currentPackage.asStateFlow()
    private val currentCarInfo = MutableStateFlow(false)
    val showingCarInfo = currentCarInfo.asStateFlow()
    private var warnedAboutFallback = false
    private var session: Session? = null
    private var poll: Job? = null

    suspend fun sendApp(app: AppComponent): SceneOutcome = send(app.packageName) { shell.sendMiddleStripApp(it, app) }

    /** Closes the strip window and gives the car its widgets back, when [packageName] was the app on it. */
    suspend fun closeIfShowing(packageName: String) = withContext(Dispatchers.Main.immediate) {
        mutex.withLock {
            val current = session ?: return@withLock
            if (currentPackage.value == packageName) close(current)
        }
    }

    suspend fun sendForeground(): SceneOutcome = send(move = shell::moveForegroundTask)

    suspend fun setLayout(next: LongBarLayout) = withContext(Dispatchers.Main.immediate) {
        mutex.withLock {
            layout = next
            val target = session ?: return@withLock
            val previous = target.layout
            if (next == previous) return@withLock
            val windowReady = target.window.resize(next)
            val displayReady = windowReady && (next.bufferSize == previous.bufferSize || withContext(Dispatchers.IO) {
                shell.resizeMiddleStrip(target.displayId, next.region.width, next.zoom)
            })
            val visible = !currentCarInfo.value
            if (displayReady) {
                target.layout = next
                if (!target.window.showResized(visible)) close(target)
            } else {
                if (!windowReady || !target.window.resize(previous) || !target.window.showResized(visible)) close(target)
                showMessage(STRIP_RESIZE_FAILED)
            }
        }
    }

    fun toggleCarInfo() {
        scope.launch {
            mutex.withLock {
                val target = session ?: return@withLock
                setCarInfo(target, !currentCarInfo.value)
            }
        }
    }

    private suspend fun setCarInfo(target: Session, show: Boolean) {
        currentCarInfo.value = show
        target.window.setVisible(!show)
        withContext(Dispatchers.IO) { shell.setMiddleStripVisible(target.displayId, !show) }
    }

    suspend fun returnForeground(): Boolean = withContext(Dispatchers.Main.immediate) {
        mutex.withLock {
            val active = session ?: return@withLock false
            val moved = withContext(Dispatchers.IO) { shell.returnMiddleStripForeground(active.displayId) }
            if (moved) inspect(active)
            moved
        }
    }

    private suspend fun send(
        expectedPackage: String? = null,
        move: (Int) -> Boolean,
    ): SceneOutcome = withContext(Dispatchers.Main.immediate) {
        mutex.withLock {
            if (!shell.connected) return@withLock SceneOutcome.Failure(STRIP_NEEDS_SHIZUKU)
            if (!Settings.canDrawOverlays(context)) return@withLock SceneOutcome.Failure(STRIP_NEEDS_OVERLAY)
            val previous = session
            if (previous != null && !previous.window.isUsable()) close(previous)
            val existing = session
            val target = existing ?: open().getOrElse {
                return@withLock SceneOutcome.Failure(it.message ?: STRIP_DISPLAY_REFUSED)
            }
            var sent = false
            try {
                if (!target.window.isUsable()) return@withLock SceneOutcome.Failure(STRIP_WINDOW_UNAVAILABLE)
                if (!withContext(Dispatchers.IO) { move(target.displayId) }) {
                    return@withLock SceneOutcome.Failure(STRIP_MOVE_FAILED)
                }
                repeat(6) {
                    val found = withContext(Dispatchers.IO) {
                        val occupancy = shell.middleStripOccupancy(target.displayId)
                        val visible = occupancy?.firstOrNull()?.takeIf(String::isNotEmpty)
                        val matches = visible != null && (expectedPackage == null || visible == expectedPackage ||
                            shell.taskOn(expectedPackage)?.second == target.displayId)
                        occupancy.takeIf { matches }
                    }
                    if (found != null && target.window.isUsable()) {
                        if (currentCarInfo.value) setCarInfo(target, false)
                        updateOccupancy(found)
                        sent = true
                        if (existing == null) watch(target)
                        return@withLock SceneOutcome.Success
                    }
                    delay(200)
                }
                SceneOutcome.Failure(STRIP_MOVE_FAILED)
            } finally {
                if (!sent && existing == null) close(target)
            }
        }
    }

    private suspend fun open(): Result<Session> {
        val window = try {
            MiddleStripWindow(context, layout, ::windowInvalidated)
        } catch (e: RuntimeException) {
            android.util.Log.w("SAQR_GESTURE", "strip window create failed", e)
            return Result.failure(IllegalStateException(STRIP_WINDOW_UNAVAILABLE))
        }
        var opened = false
        try {
            try {
                window.attach()
            } catch (e: RuntimeException) {
                android.util.Log.w("SAQR_GESTURE", "strip window attach failed", e)
                return Result.failure(IllegalStateException(STRIP_WINDOW_UNAVAILABLE))
            }
            val surface = withTimeoutOrNull(2_500L) { window.ready.await() }
            android.util.Log.i("SAQR_GESTURE", "strip surface ready=${surface != null} usable=${window.isUsable()}")
            surface ?: return Result.failure(IllegalStateException(STRIP_WINDOW_UNAVAILABLE))
            if (!window.isUsable()) return Result.failure(IllegalStateException(STRIP_WINDOW_UNAVAILABLE))
            // Record the remote handle before cancellation can return control to the caller.
            withContext(NonCancellable) {
                val displayId = withContext(Dispatchers.IO) {
                    shell.openMiddleStrip(surface, Binder(), layout.region.width, layout.zoom)
                }
                if (displayId >= 0) session = Session(displayId, window, layout)
            }
            val target = session ?: return Result.failure(IllegalStateException(STRIP_DISPLAY_REFUSED))
            opened = true
            return Result.success(target)
        } finally {
            if (!opened) {
                val target = session
                if (target?.window === window) close(target) else window.close()
            }
        }
    }

    private fun watch(target: Session) {
        poll = scope.launch {
            while (true) {
                delay(2_000L)
                mutex.withLock {
                    if (session !== target) return@launch
                    inspect(target)
                }
            }
        }
    }

    private suspend fun inspect(target: Session) {
        if (!shell.connected || !target.window.isUsable()) {
            close(target)
            return
        }
        val occupied = withContext(Dispatchers.IO) { shell.middleStripOccupancy(target.displayId) } ?: return
        if (occupied.isEmpty()) close(target) else updateOccupancy(occupied)
    }

    private fun updateOccupancy(occupied: Array<String>) {
        currentPackage.value = occupied.first().ifEmpty { null }
        if (occupied.getOrNull(1) == "1" && !warnedAboutFallback) {
            warnedAboutFallback = true
            showMessage(STRIP_WIDGET_FALLBACK)
        }
    }

    private fun windowInvalidated() {
        scope.launch {
            mutex.withLock {
                val current = session ?: return@withLock
                if (!current.window.isUsable()) close(current)
            }
        }
    }

    private suspend fun close(target: Session) {
        if (session !== target) return
        session = null
        currentPackage.value = null
        currentCarInfo.value = false
        warnedAboutFallback = false
        poll?.cancel()
        poll = null
        target.window.close()
        withContext(Dispatchers.IO + NonCancellable) { shell.closeMiddleStrip(target.displayId) }
    }

    private data class Session(val displayId: Int, val window: MiddleStripWindow, var layout: LongBarLayout)
}
