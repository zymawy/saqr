package app.mycar.platform.shell

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.RemoteException
import android.os.IBinder
import android.util.Log
import android.view.Surface
import androidx.annotation.Keep
import app.mycar.core.ClosePolicy
import app.mycar.core.LongBarRegions
import app.mycar.core.MediaAction
import app.mycar.core.MediaSessionDump
import app.mycar.core.ShellPackagePolicy
import app.mycar.core.ShellRootTask
import app.mycar.core.ShellTasks
import app.mycar.core.StripTouchConfiguration
import kotlin.system.exitProcess

internal const val SHELL_UID = 2000
internal const val MAIN_DISPLAY = 0
internal const val GESTURE_LOG_TAG = "SAQR_GESTURE"

/** Created by Shizuku under the shell UID. Every operation checks the Saqr caller. */
@Keep
class CarShellService(context: Context) : ICarShell.Stub() {
    private val appUid = context.applicationInfo.uid
    private val userId = context.applicationInfo.uid / UIDS_PER_USER
    private val ownPackage = context.packageName
    private val packages = context.packageManager
    @Volatile
    private var gestureMonitor: ShellGestureMonitor? = null
    private var wheelWatcher: WheelKeyWatcher? = null
    @Volatile
    private var shizukuServer: IBinder? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val attachmentTimeout = Runnable {
        synchronized(this) {
            if (shizukuServer == null) {
                Log.i(GESTURE_LOG_TAG, "No Shizuku server binder was attached. Exiting car shell")
                shutdown()
            }
        }
    }
    private val serverDeath = IBinder.DeathRecipient {
        Log.i(GESTURE_LOG_TAG, "Shizuku server died. Exiting car shell")
        gestureMonitor?.close()
        shutdown()
    }
    private val middleStrip = ShellMiddleDisplay(context, userId, ::onMiddleStripOwnerDied)

    @Synchronized
    private fun onMiddleStripOwnerDied(displayId: Int) {
        if (middleStrip.id == displayId) runCatching { middleStrip.close() }
    }

    init {
        check(Process.myUid() == SHELL_UID)
        mainHandler.postDelayed(attachmentTimeout, 10_000L)
    }

    @Synchronized
    override fun watchShizukuServer(server: IBinder): Boolean {
        requireAppCaller()
        val current = shizukuServer
        if (current != null) return current == server && current.isBinderAlive
        if (!server.isBinderAlive) shutdown()
        try {
            server.linkToDeath(serverDeath, 0)
        } catch (_: RemoteException) {
            shutdown()
        }
        shizukuServer = server
        mainHandler.removeCallbacks(attachmentTimeout)
        return true
    }

    private fun hasLiveServer(): Boolean = shizukuServer?.isBinderAlive == true

    override fun taskOn(packageName: String): IntArray? {
        requireAppCaller()
        if (!allowsPackage(packageName)) return null
        val (rootId, displayId) = ShellTasks.taskOn(readRoots(), packageName, userId) ?: return null
        return intArrayOf(rootId, displayId)
    }

    @Synchronized
    override fun moveTask(rootId: Int, displayId: Int): Boolean {
        requireAppCaller()
        if (rootId < 0 || displayId < 0) return false
        val root = readRoots().singleOrNull { it.id == rootId } ?: return false
        return move(root, displayId)
    }

    @Synchronized
    override fun moveForegroundTask(displayId: Int): Boolean {
        requireAppCaller()
        if (displayId < 0) return false
        val roots = readRoots()
        val root = ShellTasks.foregroundRootOn(roots, MAIN_DISPLAY)
        android.util.Log.i("SAQR_GESTURE", "shell foreground on main=${root?.id} pkgs=${root?.tasks?.map { it.packageName }} target=$displayId roots=${roots.size}")
        if (root == null) return false
        val ok = move(root, displayId)
        android.util.Log.i("SAQR_GESTURE", "shell move root=${root.id} -> $displayId ok=$ok canMove=${root.canMove(userId, ::allowsPackage)}")
        return ok
    }

    @Synchronized
    override fun moveRunningApp(packageName: String, displayId: Int): Boolean {
        requireAppCaller()
        if (displayId < 0 || !allowsPackage(packageName)) return false
        val roots = readRoots()
        val onStrip = if (displayId == MAIN_DISPLAY) {
            ShellTasks.taskOn(roots.filter { it.displayId == middleStrip.id }, packageName, userId)
        } else null
        val (rootId, _) = onStrip ?: ShellTasks.taskOn(roots, packageName, userId) ?: return false
        val root = roots.singleOrNull { it.id == rootId } ?: return false
        return move(root, displayId)
    }

    private fun move(root: ShellRootTask, displayId: Int): Boolean {
        if (displayId == LongBarRegions.displayId || !root.canMove(userId, ::allowsPackage)) return false
        if (root.displayId == displayId) return true
        val liveMaps = root.tasks.any {
            it.packageName == StripTouchConfiguration.mapsPackage || it.topPackage == StripTouchConfiguration.mapsPackage
        }
        if (liveMaps && displayId == middleStrip.id && !middleStrip.matchesMapsInputConfiguration()) {
            Log.w("SaqrStripTouch", "Keeping Maps on its current display because the strip input configuration differs")
            return false
        }
        return AmCommand.run("display", "move-stack", root.id.toString(), displayId.toString()) != null
    }

    @Synchronized
    override fun openMiddleStrip(surface: Surface, owner: IBinder, regionWidth: Int, zoomPercent: Int): Int {
        requireAppCaller()
        if (!hasLiveServer()) return -1
        val id = middleStrip.open(surface, owner, regionWidth, zoomPercent, ::hasLiveServer)
        android.util.Log.i("SAQR_GESTURE", "shell openMiddleStrip width=$regionWidth zoom=$zoomPercent -> displayId=$id")
        return id
    }

    @Synchronized
    override fun resizeMiddleStrip(displayId: Int, regionWidth: Int, zoomPercent: Int): Boolean {
        requireAppCaller()
        return middleStrip.resize(displayId, regionWidth, zoomPercent, ::hasLiveServer)
    }

    @Synchronized
    override fun sendMiddleStripApp(displayId: Int, packageName: String, activityName: String): Boolean {
        requireAppCaller()
        if (middleStrip.id != displayId || !allowsPackage(packageName)) return false
        val roots = readRootsOrNull() ?: return false
        val rootId = ShellTasks.taskOn(roots, packageName, userId)?.first
        if (rootId != null) {
            val root = roots.singleOrNull { it.id == rootId } ?: return false
            return move(root, displayId)
        }
        val wanted = ComponentName.createRelative(packageName, activityName)
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
        val allowed = packages.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0)).any {
            val activity = it.activityInfo
            activity.packageName == wanted.packageName && activity.name == wanted.className &&
                activity.exported && activity.enabled
        }
        if (!allowed) return false
        // Android's am start --display sets ActivityOptions.setLaunchDisplayId for the launch.
        return AmCommand.run(
            "start", "--user", userId.toString(), "--display", displayId.toString(),
            "-a", Intent.ACTION_MAIN, "-c", Intent.CATEGORY_LAUNCHER,
            "-n", wanted.flattenToString(), "--activity-new-task",
        ) != null
    }

    /** Null means unreadable, empty means no tasks. Otherwise returns visible package and widget fallback. */
    @Synchronized
    override fun middleStripOccupancy(displayId: Int): Array<String>? {
        requireAppCaller()
        if (middleStrip.id != displayId) return null
        val roots = readRootsOrNull() ?: return null
        val tasks = roots.filter { it.displayId == displayId && it.userId == userId }.flatMap { it.tasks }
            .filter { it.userId == userId && allowsPackage(it.packageName) }
        val visiblePackage = tasks.firstOrNull { it.visible }?.packageName
        middleStrip.observe(visiblePackage)
        return if (tasks.isEmpty()) emptyArray() else arrayOf(
            visiblePackage.orEmpty(), if (middleStrip.usesWidgetFallback) "1" else "0",
        )
    }

    @Synchronized
    override fun setMiddleStripVisible(displayId: Int, visible: Boolean) {
        requireAppCaller()
        if (middleStrip.id == displayId) middleStrip.setVisible(visible)
    }

    @Synchronized
    override fun closeMiddleStrip(displayId: Int) {
        requireAppCaller()
        if (middleStrip.id == displayId) middleStrip.close()
    }

    @Synchronized
    override fun returnMiddleStripForeground(displayId: Int): Boolean {
        requireAppCaller()
        if (middleStrip.id != displayId) return false
        val root = ShellTasks.foregroundRootOn(readRoots(), displayId) ?: return false
        return move(root, MAIN_DISPLAY)
    }

    @Synchronized
    override fun forceStop(packageName: String): Boolean {
        requireAppCaller()
        // Refused here whatever the caller asks: Saqr, its helper and MicroG are never stopped.
        if (ClosePolicy.block(packageName, system = false, ownPackage = ownPackage) != null) return false
        return allowsPackage(packageName) && AmCommand.run("force-stop", "--user", userId.toString(), packageName) != null
    }

    /** Null means the task list could not be read. Each entry is one [ClosePolicy.encode] line. */
    @Synchronized
    override fun runningApps(): Array<String>? {
        requireAppCaller()
        val roots = readRootsOrNull() ?: return null
        return ClosePolicy.running(roots, userId, middleStrip.id, LongBarRegions.displayId) { !allowsPackage(it) }
            .map(ClosePolicy::encode).toTypedArray()
    }

    override fun media(action: Int): Boolean {
        requireAppCaller()
        val command = MediaAction.entries.getOrNull(action) ?: return false
        return hasLiveServer() && AmCommand.media(command)
    }

    override fun activeMediaPackage(): String? {
        requireAppCaller()
        if (!hasLiveServer()) return null
        return AmCommand.mediaSessions()?.let { MediaSessionDump.activePackage(it, userId) }
    }

    @Synchronized
    override fun startWheelWatcher(listener: IWheelKeyListener): Boolean {
        requireAppCaller()
        if (!hasLiveServer()) return false
        val current = wheelWatcher
        if (current?.isRunning() == true) return current.owns(listener)
        current?.close()
        wheelWatcher = runCatching { WheelKeyWatcher.open(listener, ::isWheelLogOrigin) }
            .onFailure { Log.w("SaqrWheel", "Wheel button reader could not start", it) }.getOrNull()
        return wheelWatcher != null
    }

    private fun isWheelLogOrigin(uid: Int): Boolean {
        if (uid in 0 until 10_000 && uid != SHELL_UID) return true
        return packages.getPackagesForUid(uid).orEmpty().any { name ->
            if (!name.startsWith("com.autolink.")) return@any false
            val flags = runCatching { packages.getApplicationInfo(name, PackageManager.ApplicationInfoFlags.of(0)).flags }.getOrNull()
                ?: return@any false
            flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        }
    }

    @Synchronized
    override fun startGestureMonitor(width: Int, height: Int, density: Float, listener: IGestureListener): Boolean {
        requireAppCaller()
        if (!hasLiveServer() || !density.isFinite() || density <= 0f || width <= 0 || height <= 0) return false
        gestureMonitor?.close()
        gestureMonitor = try {
            ShellGestureMonitor.open(width, height, density, listener, ::hasLiveServer)
        } catch (e: LinkageError) {
            Log.w(GESTURE_LOG_TAG, "monitor open failed", e)
            null
        } catch (e: Exception) {
            Log.w(GESTURE_LOG_TAG, "monitor open failed", e)
            null
        }
        Log.i(GESTURE_LOG_TAG, "monitor started=${gestureMonitor != null}")
        return gestureMonitor != null
    }

    @Synchronized
    override fun destroy() {
        if (Binder.getCallingUid() != SHELL_UID) requireAppCaller()
        shutdown()
    }

    @Synchronized
    private fun shutdown(): Nothing {
        mainHandler.removeCallbacks(attachmentTimeout)
        gestureMonitor?.close()
        wheelWatcher?.close()
        shizukuServer?.let { runCatching { it.unlinkToDeath(serverDeath, 0) } }
        runCatching { middleStrip.close() }
        exitProcess(0)
    }

    private fun readRoots(): List<ShellRootTask> = readRootsOrNull().orEmpty()

    private fun readRootsOrNull(): List<ShellRootTask>? =
        AmCommand.run("stack", "list")?.let(ShellTasks::parse)?.takeIf { it.isNotEmpty() }

    private fun requireAppCaller() {
        if (Binder.getCallingUid() != appUid) throw SecurityException("Only Saqr can use this service")
    }

    private fun allowsPackage(packageName: String): Boolean {
        if (!ShellPackagePolicy.isCandidate(packageName, ownPackage)) return false
        return try {
            val info = packages.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            val system = info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(packageName)
            val isHome = packages.queryIntentActivities(home, PackageManager.ResolveInfoFlags.of(0)).isNotEmpty()
            ShellPackagePolicy.mayControl(packageName, ownPackage, system, isHome)
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    private companion object {
        // Android assigns each user its own range of 100,000 application UIDs.
        const val UIDS_PER_USER = 100_000
    }
}
