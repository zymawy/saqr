package app.mycar.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StripTouchTest {
    @Test
    fun permitsAConfirmedFingerDisplayWithMainInputAndDensity() {
        val dump = display(0, "sw960dp 240dpi xlrg hdr finger -keyb/v/h -nav/h") +
            display(12, "sw189dp 240dpi nrml finger -keyb/v/h -nav/h")
        assertTrue(StripTouchConfiguration.matchesMain(dump, 12))
        assertFalse(StripTouchConfiguration.matchesMain(dump, 13))
    }

    @Test
    fun refusesTouchDensityAndHardwareModeMismatches() {
        val main = display(0, "sw960dp 240dpi xlrg hdr finger -keyb/v/h -nav/h")
        val mismatches = listOf(
            "240dpi -touch -keyb/v/h -nav/h",
            "213dpi finger -keyb/v/h -nav/h",
            "240dpi finger qwerty/v/h -nav/h",
            "240dpi finger -keyb/v/h dpad/v",
            "240dpi finger",
        )
        mismatches.forEach { assertFalse(StripTouchConfiguration.matchesMain(main + display(12, it), 12), it) }
    }

    @Test
    fun registersAnExactPortWithACreateOnlyUhidPacket() {
        val port = "saqr-strip-8f14e45f"
        val packet = StripTouchPresence.registration(port, 1170, 284, ByteOrder.LITTLE_ENDIAN)
        val header = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(11, header.getInt(0))
        assertEquals(StripTouchPresence.deviceName, packet.copyOfRange(4, 132).decodeToString().trimEnd('\u0000'))
        assertEquals(port, packet.copyOfRange(132, 196).decodeToString().trimEnd('\u0000'))
        assertEquals(packet.size - 280, header.getShort(260).toInt())
        assertEquals(3, header.getShort(262).toInt())
        assertEquals(listOf<Byte>(5, 13, 9, 4), packet.drop(280).take(4))
        val log = StripTouchPresence.describeRegistration(packet, ByteOrder.LITTLE_ENDIAN)
        assertTrue("type=11" in log)
        assertTrue("name=\"Saqr Strip Touchscreen\" phys=\"$port\" uniq=\"\"" in log)
        assertTrue("rd_size=${packet.size - 280} bus=0x3 vendor=0 product=0 version=0 country=0" in log)
        assertTrue("rd_data=${packet.toHexString(280, packet.size)}" in log)
        assertFailsWith<IllegalArgumentException> { StripTouchPresence.registration("a".repeat(64), 1170, 284) }
    }

    @Test
    fun declaresTwoDirectContactsWithTheRequestedAxisLimits() {
        val packet = StripTouchPresence.registration("saqr-strip-test", 1208, 284)
        val descriptor = packet.toHexString(280, packet.size)
        val finger = "050d0922a102094215002501750195018102750795018103" +
            "0951257f7508950181020501" +
            "093026b8047510950181020931261c01751095018102c0"
        val input = "050d0904a1018501" + finger.repeat(2) + "050d09542502750895018102"
        val maxContactsFeature = "85020955b102c0"
        assertEquals(input + maxContactsFeature, descriptor)
    }

    @Test
    fun appliesTheZoomedBufferDimensionsToTheTouchAxes() {
        val size = LongBarLayout(LongBarRegions.default, LongBarZoom.default).bufferSize
        val packet = StripTouchPresence.registration("saqr-strip-test", size.width, size.height)
        val xAndY = "093026db06751095018102093126aa01751095018102" // 1755 and 426.
        val descriptor = packet.toHexString(280, packet.size)
        assertEquals(3, descriptor.split(xAndY).size) // Both contacts carry the new maxima.
    }

    @Test
    fun featureReplyEchoesTheKernelRequestAndReturnsTwoContacts() {
        val event = getReport(report = 2, type = 0)
        val reply = assertNotNull(StripTouchPresence.replyToGetReport(event, event.size, ByteOrder.LITTLE_ENDIAN))
        assertEquals(0xfedcba98u, reply.requestId)
        assertEquals(2, reply.reportNumber)
        assertTrue(reply.accepted)
        assertEquals("0a00000098badcfe000002000202", reply.packet.toHexString())
    }

    @Test
    fun rejectsOtherGetReportRequestsAndIgnoresOtherEvents() {
        val unsupported = listOf(getReport(report = 9, type = 0), getReport(report = 2, type = 2))
        unsupported.forEach { event ->
            val reply = assertNotNull(StripTouchPresence.replyToGetReport(event, event.size, ByteOrder.LITTLE_ENDIAN))
            assertFalse(reply.accepted)
            assertEquals("0a00000098badcfe16000000", reply.packet.toHexString())
        }
        val event = getReport(report = 2, type = 0)
        assertNull(StripTouchPresence.replyToGetReport(event, 9, ByteOrder.LITTLE_ENDIAN))
        event[0] = 2 // UHID_START, no response.
        assertNull(StripTouchPresence.replyToGetReport(event, event.size, ByteOrder.LITTLE_ENDIAN))
    }

    private fun getReport(report: Byte, type: Byte) = ByteBuffer.allocate(10).order(ByteOrder.LITTLE_ENDIAN)
        .putInt(9).putInt(0xfedcba98u.toInt()).put(report).put(type).array()

    private fun display(id: Int, config: String) = """
          Display: mDisplayId=$id (organized)
          overrideConfig={0.0 ?mcc0mnc ?localeList $config winConfig={ mBounds=Rect(0, 0 - 1170, 284) }}
    """.trimIndent() + "\n"
}
