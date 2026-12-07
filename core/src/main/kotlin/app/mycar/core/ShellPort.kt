package app.mycar.core

/**
 * Shell-level controls for running tasks and media sessions.
 */
interface ShellPort {
    /** True once a helper with shell rights is attached. */
    val connected: Boolean

    /** Moves the task to the display. False when it could not be done. */
    fun moveTask(taskId: Int, displayId: Int): Boolean

    /** Stops every process of the package. False when it could not be done. */
    fun forceStop(pkg: String): Boolean

    /** Sends one of the fixed transport commands to Android's media session. */
    fun media(action: MediaAction): Boolean
}

/** No helper: nothing can be moved or stopped. */
object NoShell : ShellPort {
    override val connected: Boolean = false
    override fun moveTask(taskId: Int, displayId: Int): Boolean = false
    override fun forceStop(pkg: String): Boolean = false
    override fun media(action: MediaAction): Boolean = false
}
