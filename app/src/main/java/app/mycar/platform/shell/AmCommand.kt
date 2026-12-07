package app.mycar.platform.shell

import app.mycar.core.MediaAction
import java.io.InputStream
import java.io.IOException
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

internal object AmCommand {
    private const val MAX_OUTPUT_BYTES = 256 * 1024
    private const val TIMEOUT_MS = 1800L

    // Arguments come from the typed Binder operations. No shell evaluates them.
    fun run(vararg arguments: String): String? = runCommand("/system/bin/am", *arguments)

    /** Collect device descriptions and axis bounds without reading touch events. */
    fun inputDevices(): String? = runCommand("/system/bin/getevent", "-lp")
    fun inputViewports(): String? = runCommand("/system/bin/dumpsys", "input")
    fun displayWindows(): String? = runCommand("/system/bin/dumpsys", "window", "windows")
    fun displayConfigurations(): String? = runCommand("/system/bin/dumpsys", "window", "displays")
    fun media(action: MediaAction): Boolean = runCommand("/system/bin/cmd", "media_session", "dispatch", action.shellArgument) != null
    fun mediaSessions(): String? = runCommand("/system/bin/dumpsys", "media_session")

    private fun runCommand(vararg arguments: String): String? {
        val child = try {
            ProcessBuilder(*arguments).redirectErrorStream(true).start()
        } catch (_: IOException) {
            return null
        }

        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MS)
        val output = FutureTask { child.inputStream.use { it.readBoundedOutput() } }
        Thread(output, "saqr-am-output").apply { isDaemon = true }.start()
        return try {
            val text = output.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)
            if (text == null || !child.waitFor(deadline - System.nanoTime(), TimeUnit.NANOSECONDS) || child.exitValue() != 0) {
                null
            } else {
                text.takeUnless { it.lineSequence().any { line -> reportsError(line.trimStart()) } }
            }
        } catch (_: TimeoutException) {
            null
        } catch (_: ExecutionException) {
            null
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } finally {
            child.destroyForcibly()
            output.cancel(true)
        }
    }

    private fun InputStream.readBoundedOutput(): String? {
        val bytes = readNBytes(MAX_OUTPUT_BYTES + 1)
        return if (bytes.size <= MAX_OUTPUT_BYTES) bytes.decodeToString() else null
    }

    private fun reportsError(line: String) = line.startsWith("Error", ignoreCase = true) ||
        line.startsWith("Exception", ignoreCase = true)
}
