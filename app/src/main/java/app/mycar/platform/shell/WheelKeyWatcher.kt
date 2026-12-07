package app.mycar.platform.shell

import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import app.mycar.core.WheelKeyDebounce
import app.mycar.core.WheelKeys
import java.util.concurrent.atomic.AtomicBoolean

/** Only sends the three known down codes, from logd records with a trusted origin UID. */
internal class WheelKeyWatcher private constructor(
    private val process: java.lang.Process,
    private val listener: IWheelKeyListener,
    private val isTrustedUid: (Int) -> Boolean,
    private val ignoreUntilMs: Long,
) : IBinder.DeathRecipient, AutoCloseable {
    private val closed = AtomicBoolean()
    private val owner = listener.asBinder()

    fun owns(candidate: IWheelKeyListener): Boolean = owner == candidate.asBinder()
    fun isRunning(): Boolean = !closed.get() && process.isAlive

    override fun binderDied() = close()

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        process.destroyForcibly()
        runCatching { owner.unlinkToDeath(this, 0) }
    }

    private fun read() {
        val debounce = WheelKeyDebounce()
        try {
            process.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    if (closed.get()) break
                    val now = SystemClock.elapsedRealtime()
                    if (now < ignoreUntilMs) continue
                    val (code, uid) = WheelKeys.parse(line) ?: continue
                    if (uid != null && isTrustedUid(uid) && debounce.accepts(code, now)) {
                        Log.i(TAG, "wheel press $code")
                        listener.onWheelPress(code)
                    }
                }
            }
        } catch (error: Exception) {
            if (!closed.get()) Log.w(TAG, "Wheel button reader stopped", error)
        } finally {
            val ended = !closed.get()
            close()
            if (ended) runCatching { listener.onUnavailable() }
        }
    }

    companion object {
        private const val TAG = "SaqrWheel"
        private const val STARTUP_MS = 300L

        fun open(listener: IWheelKeyListener, isTrustedUid: (Int) -> Boolean): WheelKeyWatcher {
            val process = ProcessBuilder(
                "/system/bin/logcat", "-T", "1", "-v", "brief", "-v", "uid", "InputManager:I", "*:S",
            ).redirectErrorStream(true).start()
            // Discard the initial history printed by -T 1 before handling live presses.
            val watcher = WheelKeyWatcher(process, listener, isTrustedUid, SystemClock.elapsedRealtime() + STARTUP_MS)
            try {
                watcher.owner.linkToDeath(watcher, 0)
                Thread(watcher::read, "saqr-wheel-buttons").apply { isDaemon = true }.start()
            } catch (error: Throwable) {
                watcher.close()
                throw error
            }
            return watcher
        }
    }
}
