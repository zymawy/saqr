package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class UploadRequestValidatorTest {
    private val host = "192.168.1.12:43210"
    private val headers = mapOf("host" to host, "content-type" to "application/vnd.android.package-archive", "content-length" to "14")

    @Test
    fun `opening the pairing page does not consume the token and upload consumes it once`() {
        val token = PairingToken.generate(timeSource = TestTimeSource())
        val validator = UploadRequestValidator(token, host)
        val path = "/upload/${token.qrValue}"

        assertEquals(UploadDecision.OpenPage, validator.validate(UploadRequest("GET", path, mapOf("host" to host))))
        val request = UploadRequest("POST", path, headers + ("x-apk-name" to "../player.APK"))
        assertEquals(UploadDecision.Accept(14, "player.apk"), validator.validate(request))
        assertEquals(403, assertIs<UploadDecision.Reject>(validator.validate(request)).status)
    }

    @Test
    fun `strict framing and size rejection leave the link usable`() {
        val token = PairingToken.generate(timeSource = TestTimeSource())
        val validator = UploadRequestValidator(token, host, maxBytes = 14)
        val path = "/upload/${token.qrValue}"
        val invalidHeaders = listOf(
            (headers - "content-length") to 411,
            (headers + ("content-length" to "0")) to 413,
            (headers + ("content-length" to "15")) to 413,
            (headers + ("content-length" to "9223372036854775808")) to 413,
            (headers + ("content-length" to "+14")) to 400,
            (headers + ("transfer-encoding" to "chunked")) to 400,
            (headers + ("content-type" to "text/html")) to 415,
        )

        for ((supplied, code) in invalidHeaders) {
            assertEquals(code, assertIs<UploadDecision.Reject>(validator.validate(UploadRequest("POST", path, supplied))).status)
        }
        assertIs<UploadDecision.Accept>(validator.validate(UploadRequest("POST", path, headers)))
    }

    @Test
    fun `wrong token origin and host do not redeem and expiry prevents further use`() {
        val time = TestTimeSource()
        val token = PairingToken.generate(ttl = 2.seconds, timeSource = time)
        val validator = UploadRequestValidator(token, host)
        val path = "/upload/${token.qrValue}"

        for (request in listOf(
            UploadRequest("POST", "$path-extra", headers),
            UploadRequest("POST", path, headers + ("origin" to "http://other-host")),
            UploadRequest("POST", path, headers + ("host" to "other-host")),
        )) {
            assertEquals(403, assertIs<UploadDecision.Reject>(validator.validate(request)).status)
        }
        assertEquals(UploadDecision.OpenPage, validator.validate(UploadRequest("GET", path, mapOf("host" to host))))
        time += 2.seconds
        assertEquals(403, assertIs<UploadDecision.Reject>(validator.validate(UploadRequest("POST", path, headers))).status)
    }

    @Test
    fun `browser condensed IPv6 host and origin represent the same Wi-Fi address`() {
        val token = PairingToken.generate(timeSource = TestTimeSource())
        val validator = UploadRequestValidator(token, "[fd00:0:0:0:0:0:0:8]:43210")
        val browserHeaders = headers + mapOf("host" to "[fd00::8]:43210", "origin" to "http://[fd00::8]:43210")

        assertIs<UploadDecision.Accept>(validator.validate(UploadRequest("POST", "/upload/${token.qrValue}", browserHeaders)))
    }
}
