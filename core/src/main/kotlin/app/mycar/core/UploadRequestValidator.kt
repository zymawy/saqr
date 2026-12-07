package app.mycar.core

import java.net.InetAddress
import java.net.UnknownHostException

data class UploadRequest(val method: String, val path: String, val headers: Map<String, String>)

sealed interface UploadDecision {
    data object OpenPage : UploadDecision
    data class Accept(val contentLength: Long, val fileName: String) : UploadDecision
    data class Reject(val status: Int, val reason: String) : UploadDecision
}

class UploadRequestValidator(
    private val token: PairingToken,
    private val authority: String,
    private val maxBytes: Long = MAX_APK_BYTES,
) {
    init { require(maxBytes > 0) }

    /** Expects lowercase header names. Only a well-formed POST redeems the token. */
    fun validate(request: UploadRequest): UploadDecision {
        val headers = request.headers
        val origin = headers["origin"]
        if (!matchesAuthority(headers["host"]) ||
            (origin != null && (!origin.startsWith("http://") || !matchesAuthority(origin.removePrefix("http://"))))
        ) {
            return UploadDecision.Reject(403, "Use the original pairing link.")
        }
        if (!request.path.startsWith(PATH_PREFIX)) return UploadDecision.Reject(404, "Pairing link not found.")
        val candidate = request.path.removePrefix(PATH_PREFIX)
        if (!token.matches(candidate)) return expired()
        if ("transfer-encoding" in headers || "expect" in headers) {
            return UploadDecision.Reject(400, "Send a fixed-length APK body.")
        }

        return when (request.method) {
            "GET" -> if (headers["content-length"] == null || headers["content-length"] == "0") {
                UploadDecision.OpenPage
            } else {
                UploadDecision.Reject(400, "This request must not contain a body.")
            }
            "POST" -> validateUpload(candidate, headers)
            else -> UploadDecision.Reject(405, "Use GET or POST.")
        }
    }

    private fun validateUpload(candidate: String, headers: Map<String, String>): UploadDecision {
        val type = headers["content-type"]?.lowercase()
        if (type != "application/vnd.android.package-archive" && type != "application/octet-stream") {
            return UploadDecision.Reject(415, "Choose an APK file.")
        }
        val declared = headers["content-length"] ?: return UploadDecision.Reject(411, "An APK length is required.")
        if (declared.isEmpty() || declared.any { it !in '0'..'9' }) {
            return UploadDecision.Reject(400, "The APK length is invalid.")
        }
        val length = declared.toLongOrNull()
        if (length == null || length !in 1..maxBytes) return UploadDecision.Reject(413, "The APK size is outside the limit.")
        if (!token.verify(candidate)) return expired()
        return UploadDecision.Accept(length, sanitizeApkFileName(headers["x-apk-name"]))
    }

    private fun expired() = UploadDecision.Reject(403, "The pairing link is invalid, expired, or already used.")

    private fun matchesAuthority(value: String?): Boolean {
        if (value == authority) return true
        if (value == null || !authority.startsWith('[')) return false
        val supplied = IPV6_AUTHORITY.matchEntire(value) ?: return false
        val expected = IPV6_AUTHORITY.matchEntire(authority) ?: return false
        if (supplied.groupValues[2] != expected.groupValues[2]) return false
        return try {
            InetAddress.getByName(supplied.groupValues[1]) == InetAddress.getByName(expected.groupValues[1])
        } catch (_: UnknownHostException) {
            false
        }
    }

    companion object {
        const val PATH_PREFIX = "/upload/"
        private val IPV6_AUTHORITY = Regex("\\[([0-9a-fA-F]*:[0-9a-fA-F:]*)]:(\\d+)")
    }
}
