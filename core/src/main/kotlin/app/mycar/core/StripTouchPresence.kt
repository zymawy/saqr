package app.mycar.core

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Declares a multitouch touchscreen and answers the kernel's feature query. */
object StripTouchPresence {
    const val deviceName = "Saqr Strip Touchscreen"
    const val eventBufferSize = 4376
    private const val MAX_CONTACTS = 2
    private const val TOUCH_REPORT_ID = 1
    private const val CONTACT_MAX_REPORT_ID = 2
    private const val UHID_GET_REPORT = 9
    private const val UHID_GET_REPORT_REPLY = 10
    private const val UHID_FEATURE_REPORT = 0

    fun registration(port: String, width: Int, height: Int, order: ByteOrder = ByteOrder.nativeOrder()): ByteArray {
        require(port.length in 1 until PHYS_LENGTH && port.all { it.isLetterOrDigit() && it.code < 128 || it == '-' })
        require(width in 1..0x7fff && height in 1..0x7fff)
        val descriptor = descriptor(width, height)
        val out = ByteBuffer.allocate(DESCRIPTOR_OFFSET + descriptor.size).order(order)
        out.putInt(11) // UHID_CREATE2
        out.put(deviceName.encodeToByteArray())
        out.position(PHYS_OFFSET)
        out.put(port.encodeToByteArray())
        out.position(METADATA_OFFSET)
        out.putShort(descriptor.size.toShort())
        out.putShort(3) // BUS_USB
        out.putInt(0).putInt(0).putInt(0).putInt(0)
        out.put(descriptor)
        return out.array()
    }

    data class FeatureReply(val requestId: UInt, val reportNumber: Int, val accepted: Boolean, val packet: ByteArray)

    fun replyToGetReport(
        request: ByteArray,
        size: Int,
        order: ByteOrder = ByteOrder.nativeOrder(),
    ): FeatureReply? {
        if (size !in 10..request.size) return null
        val incoming = ByteBuffer.wrap(request, 0, size).order(order)
        if (incoming.int != UHID_GET_REPORT) return null
        val requestId = incoming.int
        val report = incoming.get().toUByte().toInt()
        val reportType = incoming.get().toUByte().toInt()
        val accepted = reportType == UHID_FEATURE_REPORT && report == CONTACT_MAX_REPORT_ID
        val dataSize = if (accepted) 2 else 0
        val outgoing = ByteBuffer.allocate(12 + dataSize).order(order)
        outgoing.putInt(UHID_GET_REPORT_REPLY)
        outgoing.putInt(requestId)
        outgoing.putShort(if (accepted) 0 else 22) // EINVAL for unsupported requests.
        outgoing.putShort(dataSize.toShort())
        if (accepted) outgoing.put(CONTACT_MAX_REPORT_ID.toByte()).put(MAX_CONTACTS.toByte())
        return FeatureReply(requestId.toUInt(), report, accepted, outgoing.array())
    }

    /** Decode the exact bytes passed to the kernel so the logs can expose layout mistakes. */
    fun describeRegistration(packet: ByteArray, order: ByteOrder = ByteOrder.nativeOrder()): String {
        val header = ByteBuffer.wrap(packet).order(order)
        fun text(start: Int, end: Int) = packet.decodeToString(start, end).substringBefore('\u0000')
        val name = text(4, PHYS_OFFSET)
        val phys = text(PHYS_OFFSET, UNIQ_OFFSET)
        val uniq = text(UNIQ_OFFSET, METADATA_OFFSET)
        val descriptorSize = header.getShort(METADATA_OFFSET).toUShort()
        val bus = header.getShort(METADATA_OFFSET + 2).toUShort()
        val vendor = header.getInt(METADATA_OFFSET + 4).toUInt()
        val product = header.getInt(METADATA_OFFSET + 8).toUInt()
        val version = header.getInt(METADATA_OFFSET + 12).toUInt()
        val country = header.getInt(METADATA_OFFSET + 16).toUInt()
        val hex = packet.toHexString(DESCRIPTOR_OFFSET, packet.size)
        return "type=${header.getInt(0)} bytes=${packet.size} name=\"$name\" phys=\"$phys\" uniq=\"$uniq\" " +
            "rd_size=$descriptorSize bus=0x${bus.toString(16)} vendor=$vendor product=$product " +
            "version=$version country=$country rd_data=$hex"
    }

    private const val PHYS_LENGTH = 64
    private const val PHYS_OFFSET = 4 + 128
    private const val UNIQ_OFFSET = PHYS_OFFSET + PHYS_LENGTH
    private const val METADATA_OFFSET = UNIQ_OFFSET + 64
    private const val DESCRIPTOR_OFFSET = METADATA_OFFSET + 20
    private fun descriptor(width: Int, height: Int): ByteArray = buildList<Byte> {
        fun bytes(vararg values: Int) = values.forEach { add(it.toByte()) }
        fun axis(usage: Int, max: Int) {
            bytes(0x09, usage, 0x26, max and 0xff, max shr 8) // Usage, 16-bit logical maximum.
            bytes(0x75, 16, 0x95, 1, 0x81, 0x02) // Input (data, variable, absolute).
        }
        bytes(0x05, 0x0D, 0x09, 0x04, 0xA1, 0x01) // Digitizers, touchscreen application.
        bytes(0x85, TOUCH_REPORT_ID)
        repeat(MAX_CONTACTS) {
            bytes(0x05, 0x0D, 0x09, 0x22, 0xA1, 0x02) // Finger logical collection.
            bytes(0x09, 0x42, 0x15, 0, 0x25, 1) // Tip Switch, 0 or 1.
            bytes(0x75, 1, 0x95, 1, 0x81, 0x02)
            bytes(0x75, 7, 0x95, 1, 0x81, 0x03) // Byte padding.
            bytes(0x09, 0x51, 0x25, 127) // Contact Identifier selects Linux's multitouch group.
            bytes(0x75, 8, 0x95, 1, 0x81, 0x02)
            bytes(0x05, 0x01) // Generic Desktop, X and Y.
            axis(0x30, width)
            axis(0x31, height)
            bytes(0xC0)
        }
        bytes(0x05, 0x0D, 0x09, 0x54, 0x25, MAX_CONTACTS) // Contact Count, per-frame input.
        bytes(0x75, 8, 0x95, 1, 0x81, 0x02)
        bytes(0x85, CONTACT_MAX_REPORT_ID, 0x09, 0x55) // Contact Count Maximum feature.
        bytes(0xB1, 0x02, 0xC0)
    }.toByteArray()
}
