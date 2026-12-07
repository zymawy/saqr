package app.mycar.platform.install

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import app.mycar.core.ApkPayload
import app.mycar.core.copyApkPayload
import app.mycar.core.sanitizeApkFileName
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal data class CachedApk(val file: File, val name: String, val payload: ApkPayload)

internal class ApkCache(private val context: Context) {
    fun temporaryFile(): File = File.createTempFile("saqr-apk-", ".apk", context.cacheDir)

    fun fromUri(uri: Uri, destination: File, progress: (Long, Long?) -> Unit): CachedApk {
        require(uri.scheme == "content") { "Choose a document from the Android file picker." }
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        val input = resolver.openInputStream(uri) ?: throw IOException("The document could not be opened.")
        return input.use { stage(it, destination, name, null, progress) }
    }

    fun fromFile(file: File, destination: File, progress: (Long, Long?) -> Unit): CachedApk {
        require(file.isFile) { "Choose an APK file." }
        return file.inputStream().use { stage(it, destination, file.name, file.length(), progress) }
    }

    fun download(url: String, destination: File, progress: (Long, Long?) -> Unit): CachedApk {
        var current = httpsUri(url)
        repeat(6) {
            val connection = current.toURL().openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.setRequestProperty("Accept-Encoding", "identity")
                val status = connection.responseCode
                if (status in REDIRECTS) {
                    val location = connection.getHeaderField("Location") ?: throw IOException("The download redirect has no address.")
                    current = httpsUri(current.resolve(location).toString())
                    return@repeat
                }
                if (status != 200) throw IOException("The download returned HTTP $status.")
                val size = connection.contentLengthLong.takeIf { it >= 0 }
                return connection.inputStream.use { stage(it, destination, current.path, size, progress) }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("The download redirected too many times.")
    }

    private fun httpsUri(url: String): URI {
        val uri = URI.create(url)
        require(uri.scheme.equals("https", ignoreCase = true) && uri.host != null && uri.userInfo == null) {
            "Enter a direct HTTPS APK link without credentials."
        }
        return uri
    }

    private fun stage(
        input: InputStream, destination: File, name: String?, size: Long?, progress: (Long, Long?) -> Unit,
    ): CachedApk {
        progress(0, size)
        val contents = destination.outputStream().buffered().use { output ->
            copyApkPayload(input, output, expectedBytes = size) { bytes ->
                if (Thread.currentThread().isInterrupted) throw InterruptedIOException("The APK import was cancelled.")
                progress(bytes, size)
            }
        }
        return CachedApk(destination, sanitizeApkFileName(name), contents)
    }

    private companion object {
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
    }
}
