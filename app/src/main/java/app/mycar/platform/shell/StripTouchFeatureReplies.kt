package app.mycar.platform.shell

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import android.util.Log
import app.mycar.core.StripTouchPresence
import java.io.FileDescriptor

/** Answers the probe's contact-count feature request even while CREATE2 is in progress. */
internal class StripTouchFeatureReplies(private val fd: FileDescriptor, private val debug: Boolean) : AutoCloseable {
    @Volatile private var closed = false

    fun start() {
        Thread(::read, "saqr-strip-features").apply { isDaemon = true }.start()
    }

    override fun close() = synchronized(fd) {
        if (closed) return@synchronized
        closed = true
        runCatching { Os.close(fd) }.onFailure { Log.w(TAG, "Could not close the strip UHID descriptor", it) }
        Unit
    }

    private fun read() {
        val poll = StructPollfd().apply {
            fd = this@StripTouchFeatureReplies.fd
            events = OsConstants.POLLIN.toShort()
        }
        val pollList = arrayOf(poll)
        val event = ByteArray(StripTouchPresence.eventBufferSize)
        try {
            while (!closed) {
                if (Os.poll(pollList, 125) == 0) continue
                if (poll.revents.toInt() and OsConstants.POLLIN == 0) return
                synchronized(fd) {
                    if (closed) return
                    val count = try {
                        Os.read(fd, event, 0, event.size)
                    } catch (error: ErrnoException) {
                        if (error.errno == OsConstants.EAGAIN) return@synchronized
                        throw error
                    }
                    if (count <= 0) return
                    val reply = StripTouchPresence.replyToGetReport(event, count) ?: return@synchronized
                    check(Os.write(fd, reply.packet, 0, reply.packet.size) == reply.packet.size)
                    if (debug) Log.d(TAG, "UHID_GET_REPORT id=${reply.requestId} report=${reply.reportNumber} accepted=${reply.accepted}")
                }
            }
        } catch (error: Exception) {
            if (!closed) Log.w(TAG, "UHID feature reader failed", error)
        }
    }

    private companion object {
        const val TAG = "SaqrStripTouch"
    }
}
