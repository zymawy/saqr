package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WheelKeysTest {
    @Test
    fun parsesTheCapturedDownEventsAndPreservesLogdOriginMetadata() {
        for (code in 502..504) {
            assertEquals(WheelKeys.Press(code, null), WheelKeys.parse("I InputManager: InputManager onKeyEvent keyCode = $code Action = 0"))
            assertEquals(WheelKeys.Press(code, 1000), WheelKeys.parse("I/InputManager( 1000:  907): InputManager onKeyEvent keyCode = $code Action = 0"))
        }
        assertEquals(WheelKeys.Press(502, 0), WheelKeys.parse("I/InputManager( root: 1234): InputManager onKeyEvent keyCode = 502 Action = 0"))
    }

    @Test
    fun ignoresOtherKeysLogsAndNonDownActions() {
        val lines = listOf(
            "I/InputManager( 1000:  907): InputManager onKeyEvent keyCode = 502 Action = 1",
            "I/InputManager( 1000:  907): InputManager onKeyEvent keyCode = 502 Action = 10",
            "I/InputManager( 1000:  907): InputManager onKeyEvent keyCode = 66 Action = 0",
            "I/InputService( 1000:  907): InputManager onKeyEvent keyCode = 502 Action = 0",
            "I/InputService( 1000:  907): KEYCODE_nullptr",
            "W/InputManager: InputManager onKeyEvent keyCode = 502 Action = 0",
            "I/InputManager: InputManager onKeyEvent keyCode = 502 Action = 0 extra",
        )
        lines.forEach { assertNull(WheelKeys.parse(it), it) }
    }

    @Test
    fun suppressesTriplicateDownEventsPerCodeFor150Millis() {
        val gate = WheelKeyDebounce()
        assertTrue(gate.accepts(502, 1_000))
        assertFalse(gate.accepts(502, 1_003))
        assertFalse(gate.accepts(502, 1_010))
        assertTrue(gate.accepts(503, 1_011))
        assertFalse(gate.accepts(502, 1_149))
        assertTrue(gate.accepts(502, 1_150))
        assertFalse(gate.accepts(503, 1_160))
        assertTrue(gate.accepts(503, 1_161))
        assertFalse(gate.accepts(503, 1_150))
        assertFalse(gate.accepts(66, 2_000))
    }
}
