package app.mycar.core

import app.mycar.core.EvdevTouchFrames.Companion.ABS_MT_POSITION_X
import app.mycar.core.EvdevTouchFrames.Companion.ABS_MT_POSITION_Y
import app.mycar.core.EvdevTouchFrames.Companion.ABS_MT_SLOT
import app.mycar.core.EvdevTouchFrames.Companion.ABS_MT_TRACKING_ID
import app.mycar.core.EvdevTouchFrames.Companion.EV_ABS
import app.mycar.core.EvdevTouchFrames.Companion.EV_SYN
import app.mycar.core.EvdevTouchFrames.Companion.SYN_DROPPED
import app.mycar.core.EvdevTouchFrames.Companion.SYN_REPORT
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EvdevTouchTest {
    @Test
    fun decodesSplit64BitRecordsAndSignedTrackingId() {
        val bytes = record(1234, EV_ABS, ABS_MT_SLOT, 1) + record(1256, EV_ABS, ABS_MT_TRACKING_ID, -1)
        val events = mutableListOf<EvdevEvent>()
        val decoder = EvdevEventDecoder()
        decoder.read(bytes.copyOfRange(0, 13), emit = events::add)
        assertEquals(emptyList(), events)
        decoder.read(bytes.copyOfRange(13, bytes.size), emit = events::add)
        assertEquals(listOf(EvdevEvent(1234, EV_ABS, ABS_MT_SLOT, 1), EvdevEvent(1256, EV_ABS, ABS_MT_TRACKING_ID, -1)), events)
    }

    @Test
    fun classifiesTwoFingerSwipeFromBothProtocolBSlots() {
        val bytes = contact(100, 0, 22, 100, 850) + record(100, EV_SYN, SYN_REPORT, 0) +
            contact(140, 1, 25, 240, 850) + record(140, EV_SYN, SYN_REPORT, 0) +
            abs(250, ABS_MT_POSITION_Y, 400) + abs(250, ABS_MT_SLOT, 0) +
            abs(250, ABS_MT_POSITION_Y, 420) + record(250, EV_SYN, SYN_REPORT, 0) +
            abs(265, ABS_MT_TRACKING_ID, -1) + record(265, EV_SYN, SYN_REPORT, 0)
        val result = decodeSwipe(bytes)
        assertEquals(listOf(SwipePhase.DOWN, SwipePhase.POINTER_DOWN, SwipePhase.MOVE, SwipePhase.POINTER_UP), result.first)
        assertEquals(listOf(SwipeDirection.UP), result.second)
    }

    @Test
    fun aDroppedFrameCancelsTheSwipe() {
        val bytes = contact(100, 0, 22, 100, 850) + contact(100, 1, 25, 240, 850) +
            record(100, EV_SYN, SYN_REPORT, 0) + record(140, EV_SYN, SYN_DROPPED, 0) +
            abs(141, ABS_MT_POSITION_Y, 400) + record(141, EV_SYN, SYN_REPORT, 0) +
            abs(250, ABS_MT_SLOT, 0) + abs(250, ABS_MT_TRACKING_ID, -1) + record(250, EV_SYN, SYN_REPORT, 0)
        assertEquals(listOf(SwipePhase.DOWN, SwipePhase.POINTER_DOWN, SwipePhase.CANCEL), decodeSwipe(bytes).first)
        assertEquals(emptyList(), decodeSwipe(bytes).second)
    }

    @Test
    fun usesMainViewportAndRefusesAmbiguousOrKeyboardDevices() {
        fun device(index: Int, maxX: Int, maxY: Int, name: String = "QVM virtio-input (touchscreen)") = """
            add device ${index + 1}: /dev/input/event$index
              name:     "$name"
                ABS (0003): ABS_MT_SLOT           : value 0, min 0, max 9, fuzz 0
                            ABS_MT_POSITION_X     : value 0, min 0, max $maxX, fuzz 0
                            ABS_MT_POSITION_Y     : value 0, min 0, max $maxY, fuzz 0
                            ABS_MT_TRACKING_ID    : value 0, min 0, max 65535, fuzz 0
        """.trimIndent()
        val devices = listOf(device(0, 32767, 32767), device(2, 32767, 32767),
            device(3, 2559, 1439, "Qualcomm vdev-virtio-keyboard")).joinToString("\n")
        val viewports = """
            Event Hub State:
              Devices:
                11: QVM virtio-input (touchscreen)
                  Path: /dev/input/event2
                12: QVM virtio-input (touchscreen)
                  Path: /dev/input/event0
            Input Reader State (Nums of device: 2):
              Device 6: QVM virtio-input (touchscreen)
                EventHub Devices: [ 11 ]
                Viewport INTERNAL: displayId=0, uniqueId=local:123
              Device 7: QVM virtio-input (touchscreen)
                EventHub Devices: [ 12 ]
                Viewport EXTERNAL: displayId=4, uniqueId=local:456
        """.trimIndent()
        assertEquals("/dev/input/event2", EvdevTouchDevices.main(devices, viewports, 2560, 1440)?.path)
        assertNull(EvdevTouchDevices.main(devices, "", 2560, 1440))
        val exactAxes = device(0, 1919, 479) + "\n" + device(2, 2559, 1439)
        assertEquals("/dev/input/event2", EvdevTouchDevices.main(exactAxes, "", 2560, 1440)?.path)
        assertNull(EvdevTouchDevices.main(exactAxes, viewports.replace("displayId=0", "displayId=5"), 2560, 1440))
    }

    private fun decodeSwipe(bytes: ByteArray): Pair<List<SwipePhase>, List<SwipeDirection>> {
        val phases = mutableListOf<SwipePhase>()
        val directions = mutableListOf<SwipeDirection>()
        val frames = EvdevTouchFrames(EvdevAxis(0, 2559), EvdevAxis(0, 1439), 2560, 1440, 1.5f)
        val detector = TwoFingerSwipeDetector()
        EvdevEventDecoder().read(bytes) { event ->
            frames.update(event) { sample ->
                phases += sample.phase
                detector.update(sample)?.let(directions::add)
            }
        }
        return phases to directions
    }

    private fun contact(time: Long, slot: Int, id: Int, x: Int, y: Int): ByteArray =
        abs(time, ABS_MT_SLOT, slot) + abs(time, ABS_MT_TRACKING_ID, id) +
            abs(time, ABS_MT_POSITION_X, x) + abs(time, ABS_MT_POSITION_Y, y)

    private fun abs(time: Long, code: Int, value: Int) = record(time, EV_ABS, code, value)

    private fun record(time: Long, type: Int, code: Int, value: Int): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putLong(time / 1000).putLong((time % 1000) * 1000)
            .putShort(type.toShort()).putShort(code.toShort()).putInt(value).array()
}
