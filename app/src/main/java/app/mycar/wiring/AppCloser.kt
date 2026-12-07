package app.mycar.wiring

import app.mycar.core.ClosePolicy
import app.mycar.core.RunningApp
import app.mycar.platform.MiddleStrip
import app.mycar.platform.shell.ShizukuShellPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lists and really closes apps through the shell helper. One copy serves Saqr's own screens and the
 * launcher over other apps. Protected apps are refused here, and again inside the shell service.
 */
internal class AppCloser(private val shell: ShizukuShellPort, private val strip: MiddleStrip, private val ownPackage: String) {
    val connected: Boolean get() = shell.connected

    /** Null when the helper is off or the task list cannot be read. */
    suspend fun running(): List<RunningApp>? = withContext(Dispatchers.IO) { shell.runningApps() }

    /** True when the app was stopped. If it was the app on the long bar, its window goes and the car's widgets come back. */
    suspend fun close(packageName: String): Boolean {
        if (ClosePolicy.block(packageName, system = false, ownPackage = ownPackage) != null) return false
        if (!withContext(Dispatchers.IO) { shell.forceStop(packageName) }) return false
        strip.closeIfShowing(packageName)
        return true
    }
}
