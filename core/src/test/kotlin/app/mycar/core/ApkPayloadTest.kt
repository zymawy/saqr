package app.mycar.core

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ApkPayloadTest {
    @Test
    fun `copies up to the limit and reports the digest of the copied bytes`() {
        val input = "abc".encodeToByteArray()
        val output = ByteArrayOutputStream()

        val result = copyApkPayload(input.inputStream(), output, maxBytes = 3, expectedBytes = 3)

        assertContentEquals(input, output.toByteArray())
        assertEquals(3L, result.byteCount)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result.sha256)
    }

    @Test
    fun `actual size cannot bypass a missing or understated length`() {
        for (expected in listOf(null, 3L)) {
            val output = ByteArrayOutputStream()

            assertFailsWith<ApkSizeException> {
                copyApkPayload("long".byteInputStream(), output, maxBytes = 3, expectedBytes = expected)
            }

            assertEquals(0, output.size())
        }
    }

    @Test
    fun `oversized empty and truncated inputs fail`() {
        assertFailsWith<ApkSizeException> { copyApkPayload("a".byteInputStream(), ByteArrayOutputStream(), 3, 4) }
        assertFailsWith<ApkSizeException> { copyApkPayload("".byteInputStream(), ByteArrayOutputStream(), 3) }
        assertFailsWith<ApkSizeException> { copyApkPayload("a".byteInputStream(), ByteArrayOutputStream(), 3, 2) }
    }

    @Test
    fun `file names lose path traversal special characters and excess length`() {
        val cases = mapOf(
            "../../my file.APK" to "my_file.apk",
            "C:\\Downloads\\..\\game\r\n.apk" to "game.apk",
            "./.." to "app.apk",
            null to "app.apk",
            "\"name+1\"" to "name_1.apk",
            "${"a".repeat(100)}.apk" to "${"a".repeat(72)}.apk",
        )

        for ((name, expected) in cases) assertEquals(expected, sanitizeApkFileName(name))
    }
}
