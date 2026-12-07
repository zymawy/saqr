package app.mycar.core

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

const val MAX_APK_BYTES = 256L * 1024 * 1024

data class ApkPayload(val byteCount: Long, val sha256: String)

class ApkSizeException(message: String) : IOException(message)

fun sanitizeApkFileName(name: String?): String {
    val leaf = name.orEmpty().substringAfterLast('/').substringAfterLast('\\').trim()
    val base = if (leaf.endsWith(".apk", ignoreCase = true)) leaf.dropLast(4) else leaf
    val safe = base.take(72).replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('.', '_', '-')
    return "${safe.ifEmpty { "app" }}.apk"
}

/** Copies a single body until EOF, verifying the advertised length when provided. */
fun copyApkPayload(
    source: InputStream,
    destination: OutputStream,
    maxBytes: Long = MAX_APK_BYTES,
    expectedBytes: Long? = null,
    onProgress: (Long) -> Unit = {},
): ApkPayload {
    require(maxBytes > 0)
    if (expectedBytes != null && expectedBytes !in 1..maxBytes) {
        throw ApkSizeException("The APK size must be between 1 and $maxBytes bytes.")
    }

    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(32 * 1024)
    var total = 0L
    val limit = expectedBytes ?: maxBytes
    while (true) {
        val count = source.read(buffer)
        if (count < 0) break
        if (count > limit - total) throw ApkSizeException("The APK exceeds the allowed size.")
        destination.write(buffer, 0, count)
        digest.update(buffer, 0, count)
        total += count
        onProgress(total)
    }
    if (total == 0L || (expectedBytes != null && total != expectedBytes)) {
        throw ApkSizeException("The APK was empty or the download or transfer ended early.")
    }
    return ApkPayload(total, digest.digest().toHexString())
}
