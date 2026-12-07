package app.mycar.core

/** An app with a task on one of the car's displays. [system] also covers anything Saqr may not control. */
data class RunningApp(val packageName: String, val displayId: Int, val visible: Boolean, val system: Boolean)

/** Why an app must never be closed from Saqr. */
enum class CloseBlock { SAQR, SYSTEM, SHIZUKU, SIGN_IN }

/**
 * Which apps Saqr may force-stop, and the list of what is running. Checked on both sides of the shell
 * boundary: the UI greys out what is protected, and the shell service refuses it whatever it is asked.
 */
object ClosePolicy {
    const val SAQR = "app.mycar"

    /** The helper that gives Saqr its shell rights. Closing it would cut off moving and closing. */
    const val SHIZUKU = "moe.shizuku.privileged.api"

    /** MicroG. Closing it signs Google Maps out. */
    const val MICROG = "app.revanced.android.gms"

    private const val FIELD = ":"

    fun block(packageName: String, system: Boolean, ownPackage: String = SAQR): CloseBlock? = when {
        packageName == ownPackage -> CloseBlock.SAQR
        packageName == SHIZUKU -> CloseBlock.SHIZUKU
        packageName == MICROG -> CloseBlock.SIGN_IN
        system -> CloseBlock.SYSTEM
        else -> null
    }

    /**
     * One entry per app and display from the shell's task list, for the given user. An app on the
     * strip's own virtual display is reported on the long bar, which is where the driver sees it.
     */
    fun running(
        roots: List<ShellRootTask>,
        userId: Int,
        stripDisplayId: Int?,
        longBarDisplayId: Int,
        isSystem: (String) -> Boolean,
    ): List<RunningApp> = roots.filter { it.userId == userId }
        .flatMap { root -> root.tasks.filter { it.userId == userId }.map { root.displayId to it } }
        .groupBy({ (display, task) -> task.packageName to if (display == stripDisplayId) longBarDisplayId else display }) { it.second.visible }
        .map { (key, visible) -> RunningApp(key.first, key.second, visible.any { it }, isSystem(key.first)) }

    /** The list as the shell service hands it over a binder: one short line per entry. */
    fun encode(app: RunningApp): String = listOf(app.displayId, if (app.visible) 1 else 0, if (app.system) 1 else 0, app.packageName).joinToString(FIELD)

    fun decode(line: String): RunningApp? {
        val parts = line.split(FIELD, limit = 4)
        if (parts.size != 4 || parts[3].isBlank()) return null
        val display = parts[0].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return RunningApp(parts[3], display, parts[1] == "1", parts[2] == "1")
    }
}
