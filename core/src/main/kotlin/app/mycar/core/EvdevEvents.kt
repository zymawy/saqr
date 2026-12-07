package app.mycar.core

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class EvdevEvent(val timeMs: Long, val type: Int, val code: Int, val value: Int)

/** Linux input_event on a 64-bit userspace. Reads can split a record. */
class EvdevEventDecoder(order: ByteOrder = ByteOrder.LITTLE_ENDIAN) {
    private val record = ByteBuffer.allocate(24).order(order)

    fun read(bytes: ByteArray, count: Int = bytes.size, emit: (EvdevEvent) -> Unit) {
        require(count in 0..bytes.size)
        var offset = 0
        while (offset < count) {
            val length = minOf(record.remaining(), count - offset)
            record.put(bytes, offset, length)
            offset += length
            if (record.hasRemaining()) continue
            record.flip()
            val seconds = record.long
            val micros = record.long
            val type = record.short.toInt() and 0xffff
            val code = record.short.toInt() and 0xffff
            val value = record.int
            record.clear()
            if (seconds in 0..(Long.MAX_VALUE / 1_000 - 1) && micros in 0..999_999) {
                emit(EvdevEvent(seconds * 1_000 + micros / 1_000, type, code, value))
            }
        }
    }
}

data class EvdevAxis(val min: Int, val max: Int) {
    val span: Long get() = max.toLong() - min

    fun toDp(value: Int, pixels: Int, density: Float): Double? =
        if (span > 0 && value in min..max) (value.toLong() - min).toDouble() / span * pixels / density else null
}
