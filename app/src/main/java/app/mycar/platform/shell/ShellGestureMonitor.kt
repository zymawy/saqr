package app.mycar.platform.shell

import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import android.util.Log
import app.mycar.core.EvdevEventDecoder
import app.mycar.core.EvdevTouchDevices
import app.mycar.core.EvdevTouchFrames
import app.mycar.core.TwoFingerSwipeDetector
import java.io.FileDescriptor
import java.io.IOException
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/** Reads the identified Main touchscreen with its own nonblocking, read-only event descriptor. */
internal class ShellGestureMonitor private constructor(
    private val input: FileDescriptor,
    private val readerLock: LocalSocket,
    private val frames: EvdevTouchFrames,
    private val listener: IGestureListener,
) : IBinder.DeathRecipient {
    private val closed = AtomicBoolean()
    private val owner = listener.asBinder()

    override fun binderDied() = close()

    fun close() {
        closed.set(true)
    }

    private fun run() {
        val watch = StructPollfd().apply {
            fd = input
            events = OsConstants.POLLIN.toShort()
        }
        val poll = arrayOf(watch)
        val decoder = EvdevEventDecoder(ByteOrder.nativeOrder())
        val detector = TwoFingerSwipeDetector()
        val buffer = ByteArray(24 * 32)
        try {
            while (!closed.get()) {
                if (Os.poll(poll, 250) == 0) continue
                if (watch.revents.toInt() and OsConstants.POLLIN == 0) break
                val length = try {
                    Os.read(input, buffer, 0, buffer.size)
                } catch (error: ErrnoException) {
                    if (error.errno == OsConstants.EAGAIN) continue
                    throw error
                }
                if (length <= 0) break
                decoder.read(buffer, length) { event ->
                    frames.update(event) { sample ->
                        if (!closed.get()) detector.update(sample)?.let { listener.onSwipe(it.ordinal) }
                    }
                }
            }
        } catch (error: Exception) {
            if (!closed.get()) Log.w(GESTURE_LOG_TAG, "Main touchscreen reader stopped", error)
        } finally {
            runCatching { Os.close(input) }
            runCatching { readerLock.close() }
            runCatching { owner.unlinkToDeath(this, 0) }
            if (!closed.get()) runCatching { listener.onUnavailable() }
        }
    }

    companion object {
        private const val LOCK_NAME = "app.mycar.main-touchscreen-reader"

        fun open(
            width: Int,
            height: Int,
            density: Float,
            listener: IGestureListener,
            hasLiveServer: () -> Boolean,
        ): ShellGestureMonitor {
            check(Process.is64Bit()) { "64-bit input_event ABI required" }
            val devices = AmCommand.inputDevices().orEmpty()
            val viewports = AmCommand.inputViewports().orEmpty()
            val chosen = checkNotNull(EvdevTouchDevices.main(devices, viewports, width, height)) {
                "Main touchscreen could not be identified"
            }
            val readerLock = acquireReaderLock(hasLiveServer)
            try {
                val flags = OsConstants.O_RDONLY or OsConstants.O_NONBLOCK or OsConstants.O_CLOEXEC or OsConstants.O_NOFOLLOW
                val input = Os.open(chosen.path, flags, 0)
                val monitor = ShellGestureMonitor(
                    input, readerLock, EvdevTouchFrames(chosen.x, chosen.y, width, height, density), listener,
                )
                try {
                    monitor.owner.linkToDeath(monitor, 0)
                    Thread(monitor::run, "saqr-touchscreen").apply { isDaemon = true }.start()
                } catch (failure: Throwable) {
                    runCatching { monitor.owner.unlinkToDeath(monitor, 0) }
                    runCatching { Os.close(input) }
                    throw failure
                }
                Log.i(GESTURE_LOG_TAG, "Main touchscreen ${chosen.path}, x=${chosen.x.min}..${chosen.x.max}, y=${chosen.y.min}..${chosen.y.max}")
                return monitor
            } catch (failure: Throwable) {
                runCatching { readerLock.close() }
                throw failure
            }
        }

        private fun acquireReaderLock(hasLiveServer: () -> Boolean): LocalSocket {
            val deadline = SystemClock.elapsedRealtime() + 2_000L
            while (hasLiveServer()) {
                val lock = LocalSocket()
                try {
                    lock.bind(LocalSocketAddress(LOCK_NAME, LocalSocketAddress.Namespace.ABSTRACT))
                    return lock
                } catch (error: IOException) {
                    runCatching { lock.close() }
                    if (SystemClock.elapsedRealtime() >= deadline) {
                        throw IOException("Could not acquire the exclusive Main touchscreen reader lock", error)
                    }
                    Thread.sleep(125)
                }
            }
            throw IOException("Shizuku disconnected before the touchscreen reader opened")
        }
    }
}
