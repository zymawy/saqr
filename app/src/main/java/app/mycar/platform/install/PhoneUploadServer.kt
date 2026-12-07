package app.mycar.platform.install

import app.mycar.core.MAX_APK_BYTES
import app.mycar.core.PairingToken
import app.mycar.core.UploadDecision
import app.mycar.core.UploadRequestValidator
import app.mycar.core.copyApkPayload
import java.io.BufferedInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.Inet6Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.math.min
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

internal class PhoneUploadServer(private val wifi: PhoneUploadAddress) {
    fun receive(file: File, onLink: (String) -> Unit, onProgress: (Long, Long) -> Unit): CachedApk = ServerSocket().use server@ { listener ->
        listener.bind(InetSocketAddress(wifi.address, 0), 4)
        listener.soTimeout = 500
        val ttl = 5.minutes
        val expiresAt = TimeSource.Monotonic.markNow() + ttl
        val token = PairingToken.generate(ttl)
        val ip = checkNotNull(wifi.address.hostAddress).substringBefore('%')
        val host = if (wifi.address is Inet6Address) "[$ip]" else ip
        val authority = "$host:${listener.localPort}"
        val validator = UploadRequestValidator(token, authority)
        onLink("http://$authority${UploadRequestValidator.PATH_PREFIX}${token.qrValue}")

        while (!expiresAt.hasPassedNow()) {
            checkInterrupt()
            val peer = try {
                listener.accept()
            } catch (_: SocketTimeoutException) {
                continue
            }
            peer.use connection@ { socket ->
                if (!wifi.contains(socket.inetAddress)) return@connection
                socket.soTimeout = 4_000
                val input = DeadlineInput(BufferedInputStream(socket.getInputStream()), expiresAt, TimeSource.Monotonic.markNow() + 10.seconds)
                val decision = try {
                    validator.validate(UploadHttp.readRequest(input))
                } catch (_: IOException) {
                    respond(socket, 400, "Could not read the upload request.")
                    return@connection
                }
                when (decision) {
                    UploadDecision.OpenPage -> respond(socket, 200, PAGE, html = true)
                    is UploadDecision.Reject -> respond(socket, decision.status, decision.reason)
                    is UploadDecision.Accept -> {
                        listener.close()
                        input.headerDeadline = null
                        return@server receiveBody(socket, input, decision, file, onProgress)
                    }
                }
            }
        }
        throw IOException("The phone pairing link expired.")
    }

    private fun receiveBody(
        socket: Socket,
        input: InputStream,
        upload: UploadDecision.Accept,
        file: File,
        onProgress: (Long, Long) -> Unit,
    ): CachedApk {
        try {
            val payload = file.outputStream().buffered().use { output ->
                copyApkPayload(FixedBody(input, upload.contentLength), output, expectedBytes = upload.contentLength) {
                    onProgress(it, upload.contentLength)
                }
            }
            respond(socket, 201, "APK received. Review it on Saqr.")
            return CachedApk(file, upload.fileName, payload)
        } catch (exception: IOException) {
            respond(socket, 400, "The APK transfer did not finish.")
            throw exception
        }
    }

    private fun respond(socket: Socket, status: Int, body: String, html: Boolean = false) {
        try {
            UploadHttp.respond(socket.getOutputStream(), status, body, html)
        } catch (_: IOException) {
            // A phone closing the response does not invalidate bytes already received.
        }
    }

    private class DeadlineInput(
        source: InputStream,
        private val expiresAt: TimeMark,
        var headerDeadline: TimeMark?,
    ) : FilterInputStream(source) {
        override fun read(): Int {
            checkDeadline()
            return super.read()
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            checkDeadline()
            return super.read(buffer, offset, length)
        }

        private fun checkDeadline() {
            checkInterrupt()
            if (expiresAt.hasPassedNow()) throw SocketTimeoutException("The phone pairing link expired.")
            if (headerDeadline?.hasPassedNow() == true) throw SocketTimeoutException("The upload request took too long.")
        }
    }

    private class FixedBody(source: InputStream, private var remaining: Long) : FilterInputStream(source) {
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (remaining == 0L) return -1
            val count = super.read(buffer, offset, min(length.toLong(), remaining).toInt())
            if (count > 0) remaining -= count
            return count
        }
    }

    private companion object {
        fun checkInterrupt() {
            if (Thread.currentThread().isInterrupted) throw InterruptedIOException("The transfer was cancelled.")
        }

        val PAGE = """
            <!doctype html><html lang="en"><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1"><title>Send APK to Saqr</title></head>
            <body><h1>Send APK to Saqr</h1><form id="upload">
            <label>APK file <input id="apk" type="file" accept=".apk,application/vnd.android.package-archive" required></label>
            <button>Send APK</button></form><p id="status" role="status"></p><script>
            const form = document.querySelector('#upload');
            const field = document.querySelector('#apk');
            const status = document.querySelector('#status');
            form.addEventListener('submit', async (event) => {
                event.preventDefault();
                const file = field.files[0];
                if (!file || file.size < 1 || file.size > $MAX_APK_BYTES) {
                    status.textContent = 'Choose an APK no larger than 256 MiB.';
                    return;
                }
                const button = form.querySelector('button');
                button.disabled = true;
                status.textContent = 'Sending APK';
                try {
                    const response = await fetch(location.pathname, {method: 'POST', body: file, headers: {
                        'Content-Type': 'application/vnd.android.package-archive',
                        'X-APK-Name': file.name.replace(/[^a-zA-Z0-9._-]/g, '_')
                    }});
                    status.textContent = await response.text();
                    if (!response.ok) button.disabled = false;
                } catch (_) {
                    status.textContent = 'Transfer failed. Open a new pairing link in Saqr.';
                }
            });</script></body></html>
        """.trimIndent()
    }
}
