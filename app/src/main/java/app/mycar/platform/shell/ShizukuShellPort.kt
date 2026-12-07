package app.mycar.platform.shell

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import android.view.Surface
import app.mycar.core.ClosePolicy
import app.mycar.core.RunningApp
import app.mycar.core.AppComponent
import app.mycar.core.GestureSendTargets
import app.mycar.core.LongBarRegions
import app.mycar.core.LongBarZoom
import app.mycar.core.MediaAction
import app.mycar.core.ShizukuStartStatus
import app.mycar.core.ShellPackagePolicy
import app.mycar.core.ShellPort
import app.mycar.core.SwipeDirection
import app.mycar.core.WheelKeys
import app.mycar.ui.data.MediaControls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicBoolean

enum class ShizukuStatus { RUNNING, NOT_RUNNING, NOT_ALLOWED }

enum class GestureMonitorStatus { DISCONNECTED, STARTING, SUPPORTED, UNSUPPORTED }

interface ShizukuControls {
    val status: StateFlow<ShizukuStatus>
    val gestureStatus: StateFlow<GestureMonitorStatus>
    val startupStatus: StateFlow<ShizukuStartStatus>
    fun requestPermission()
    fun retryStartup()
}

class ShizukuShellPort internal constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    startup: ShizukuStartup,
    private val targets: GestureSendTargets = GestureSendTargets(),
) : ShellPort, ShizukuControls, MediaControls {
    private val mutableStatus = MutableStateFlow(ShizukuStatus.NOT_RUNNING)
    override val status = mutableStatus.asStateFlow()
    override val startupStatus = startup.status
    private val mutableGestureStatus = MutableStateFlow(GestureMonitorStatus.DISCONNECTED)
    override val gestureStatus = mutableGestureStatus.asStateFlow()
    private val mutableMediaConnected = MutableStateFlow(false)
    override val mediaConnected = mutableMediaConnected.asStateFlow()
    private val mutableWheelAvailable = MutableStateFlow(false)
    internal val wheelAvailable = mutableWheelAvailable.asStateFlow()
    private val mutableWheelPresses = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    internal val wheelPresses = mutableWheelPresses.asSharedFlow()
    private val handler = Handler(Looper.getMainLooper())
    private val displays = context.getSystemService(DisplayManager::class.java)
    private val swipes = Channel<Swipe>()
    @Volatile
    internal var routeStripGesture: (suspend (Int) -> Boolean?)? = null
    private val args = Shizuku.UserServiceArgs(ComponentName(context, CarShellService::class.java))
        .processNameSuffix("car_shell")
        .daemon(false)
        .version(7)

    @Volatile
    private var remote: ICarShell? = null
    private var attaching: ICarShell? = null
    private var watchedServer: IBinder? = null
    private var discardStaleConnection = false
    private var binding = false

    override val connected: Boolean get() = remote?.asBinder()?.isBinderAlive == true

    private val bindingTimeout = Runnable {
        if (binding) {
            clearBinding()
            mutableGestureStatus.value = GestureMonitorStatus.UNSUPPORTED
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            if (!binding || mutableStatus.value != ShizukuStatus.RUNNING) return
            val server = watchedServer
            if (server == null || Shizuku.getBinder() != server) {
                clearBinding()
                handler.post(::refresh)
                return
            }
            val service = ICarShell.Stub.asInterface(binder)
            attaching = service
            scope.launch {
                val watching = withContext(Dispatchers.IO) {
                    runCatching { service.watchShizukuServer(server) }.getOrDefault(false)
                }
                if (attaching !== service) return@launch
                if (!watching || !server.isBinderAlive || Shizuku.getBinder() != server) {
                    clearBinding()
                    return@launch
                }
                attaching = null
                binding = false
                handler.removeCallbacks(bindingTimeout)
                remote = service
                mutableMediaConnected.value = true
                startGestureMonitor(service)
                startWheelWatcher(service)
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            val serverDied = watchedServer?.isBinderAlive == false
            watchedServer = null
            binding = false
            attaching = null
            remote = null
            mutableMediaConnected.value = false
            mutableWheelAvailable.value = false
            mutableGestureStatus.value = GestureMonitorStatus.DISCONNECTED
            handler.removeCallbacks(bindingTimeout)
            // Shizuku removes this connection from its own map after invoking this callback.
            if (serverDied) handler.post(::refresh)
        }
    }

    init {
        Shizuku.addBinderDeadListener(::refresh)
        Shizuku.addRequestPermissionResultListener { requestCode, _ ->
            if (requestCode == REQUEST_PERMISSION) refresh()
        }
        Shizuku.addBinderReceivedListenerSticky(::refresh)
        scope.launch(Dispatchers.IO) {
            for ((service, direction) in swipes) {
                val displayId = targets.screenFor(direction).value
                if (remote === service &&
                    (displayId == LongBarRegions.displayId || displays.getDisplay(displayId) != null)
                ) {
                    val routed = routeStripGesture?.invoke(displayId)
                    val moved = routed ?: (displayId != LongBarRegions.displayId &&
                        call(false) { if (this === service) moveForegroundTask(displayId) else false })
                    Log.i(GESTURE_LOG_TAG, "move to $displayId -> $moved")
                }
            }
        }
    }

    /** Recheck permission when returning from the manager, which can revoke access. */
    internal fun refresh() {
        mutableStatus.value = try {
            when {
                !Shizuku.pingBinder() || Shizuku.getVersion() < 13 || Shizuku.getUid() != SHELL_UID -> ShizukuStatus.NOT_RUNNING
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> ShizukuStatus.NOT_ALLOWED
                else -> ShizukuStatus.RUNNING
            }
        } catch (_: RuntimeException) {
            ShizukuStatus.NOT_RUNNING
        }

        if (mutableStatus.value != ShizukuStatus.RUNNING) {
            clearBinding()
            return
        }
        val server = Shizuku.getBinder() ?: return
        if (watchedServer != null && watchedServer != server) clearBinding()
        if (binding || connected) return
        try {
            if (discardStaleConnection) {
                // Only forget the old client connection. The current server owns a different helper.
                Shizuku.unbindUserService(args, connection, false)
                discardStaleConnection = false
            }
            binding = true
            watchedServer = server
            Shizuku.bindUserService(args, connection)
            handler.postDelayed(bindingTimeout, BIND_TIMEOUT_MS)
        } catch (_: RuntimeException) {
            clearBinding()
        }
    }

    override fun requestPermission() {
        if (mutableStatus.value != ShizukuStatus.NOT_ALLOWED) return
        try {
            Shizuku.requestPermission(REQUEST_PERMISSION)
        } catch (_: RuntimeException) {
            refresh()
        }
    }

    override fun retryStartup() = ShizukuStartService.request(context)

    /** Returns the running app's root task ID and display ID for [moveTask]. */
    fun taskOn(pkg: String): Pair<Int, Int>? {
        if (!ShellPackagePolicy.isCandidate(pkg, context.packageName)) return null
        val result = call<IntArray?>(null) { taskOn(pkg) } ?: return null
        return if (result.size == 2) result[0] to result[1] else null
    }

    override fun moveTask(taskId: Int, displayId: Int): Boolean =
        taskId >= 0 && displayId >= 0 && call(false) { moveTask(taskId, displayId) }

    override fun forceStop(pkg: String): Boolean =
        ShellPackagePolicy.isCandidate(pkg, context.packageName) && ClosePolicy.block(pkg, system = false, ownPackage = context.packageName) == null &&
            call(false) { forceStop(pkg) }

    override fun media(action: MediaAction): Boolean = call(false) { media(action.ordinal) }

    override suspend fun dispatchMedia(action: MediaAction): Boolean = withContext(Dispatchers.IO) { media(action) }

    override suspend fun nowPlayingPackage(): String? = withContext(Dispatchers.IO) {
        call<String?>(null) { activeMediaPackage() }
    }

    /** Every app with a task on a display, or null when the helper is off or the list cannot be read. Slow. */
    internal fun runningApps(): List<RunningApp>? = call<Array<String>?>(null) { runningApps() }?.mapNotNull(ClosePolicy::decode)

    internal fun moveRunningApp(pkg: String, displayId: Int): Boolean =
        displayId >= 0 && ShellPackagePolicy.isCandidate(pkg, context.packageName) &&
            call(false) { moveRunningApp(pkg, displayId) }

    private fun clearBinding() {
        val hadBinding = binding || remote != null
        val server = watchedServer
        binding = false
        watchedServer = null
        attaching = null
        remote = null
        mutableMediaConnected.value = false
        mutableWheelAvailable.value = false
        mutableGestureStatus.value = GestureMonitorStatus.DISCONNECTED
        handler.removeCallbacks(bindingTimeout)
        if (hadBinding) {
            if (server != null && server.isBinderAlive && server == Shizuku.getBinder()) {
                runCatching { Shizuku.unbindUserService(args, connection, true) }
            } else {
                discardStaleConnection = true
            }
        }
    }

    private fun startGestureMonitor(service: ICarShell) {
        val main = displays.getDisplay(MAIN_DISPLAY)
        if (main == null || main.rotation != Surface.ROTATION_0) {
            mutableGestureStatus.value = GestureMonitorStatus.UNSUPPORTED
            return
        }
        val density = context.createDisplayContext(main).resources.displayMetrics.density
        val mode = main.mode
        val listener = object : IGestureListener.Stub() {
            override fun onSwipe(direction: Int) {
                if (Binder.getCallingUid() != SHELL_UID) return
                val swipe = SwipeDirection.entries.getOrNull(direction) ?: return
                Log.i(GESTURE_LOG_TAG, "swipe $swipe")
                if (remote === service) swipes.trySend(Swipe(service, swipe))
            }

            override fun onUnavailable() {
                if (Binder.getCallingUid() == SHELL_UID && remote === service) {
                    mutableGestureStatus.value = GestureMonitorStatus.UNSUPPORTED
                }
            }
        }
        mutableGestureStatus.value = GestureMonitorStatus.STARTING
        scope.launch {
            val started = withContext(Dispatchers.IO) {
                call(false) {
                    this === service && startGestureMonitor(mode.physicalWidth, mode.physicalHeight, density, listener)
                }
            }
            Log.i(GESTURE_LOG_TAG, "client: monitor started=$started")
            if (remote === service && mutableGestureStatus.value == GestureMonitorStatus.STARTING) {
                mutableGestureStatus.value = if (started) GestureMonitorStatus.SUPPORTED else GestureMonitorStatus.UNSUPPORTED
            }
        }
    }

    private fun startWheelWatcher(service: ICarShell) {
        val unavailable = AtomicBoolean(false)
        val listener = object : IWheelKeyListener.Stub() {
            override fun onWheelPress(code: Int) {
                if (Binder.getCallingUid() == SHELL_UID && remote === service && code in WheelKeys.codes) {
                    mutableWheelPresses.tryEmit(code)
                }
            }

            override fun onUnavailable() {
                if (Binder.getCallingUid() != SHELL_UID) return
                unavailable.set(true)
                if (remote === service) mutableWheelAvailable.value = false
            }
        }
        scope.launch {
            val started = withContext(Dispatchers.IO) { call(false) { this === service && startWheelWatcher(listener) } }
            if (remote === service) mutableWheelAvailable.value = started && !unavailable.get()
        }
    }

    internal fun openMiddleStrip(surface: Surface, owner: IBinder, regionWidth: Int, zoom: LongBarZoom): Int =
        call(-1) { openMiddleStrip(surface, owner, regionWidth, zoom.percent) }

    internal fun resizeMiddleStrip(displayId: Int, regionWidth: Int, zoom: LongBarZoom): Boolean =
        call(false) { resizeMiddleStrip(displayId, regionWidth, zoom.percent) }

    internal fun setMiddleStripVisible(displayId: Int, visible: Boolean) =
        call(Unit) { setMiddleStripVisible(displayId, visible) }

    internal fun sendMiddleStripApp(displayId: Int, app: AppComponent): Boolean =
        call(false) { sendMiddleStripApp(displayId, app.packageName, app.activityClassName) }

    internal fun moveForegroundTask(displayId: Int): Boolean = call(false) { moveForegroundTask(displayId) }

    internal fun middleStripOccupancy(displayId: Int): Array<String>? =
        call<Array<String>?>(null) { middleStripOccupancy(displayId) }

    internal fun closeMiddleStrip(displayId: Int) = call(Unit) { closeMiddleStrip(displayId) }

    internal fun returnMiddleStripForeground(displayId: Int): Boolean =
        call(false) { returnMiddleStripForeground(displayId) }

    private inline fun <T> call(fallback: T, block: ICarShell.() -> T): T {
        val service = remote ?: return fallback
        return try {
            service.block()
        } catch (_: RemoteException) {
            fallback
        } catch (_: RuntimeException) {
            fallback
        }
    }

    private data class Swipe(val service: ICarShell, val direction: SwipeDirection)

    private companion object {
        const val REQUEST_PERMISSION = 308
        const val BIND_TIMEOUT_MS = 5000L
    }
}
