package app.mycar.core

enum class WheelAction(val media: MediaAction? = null) {
    NONE,
    NEXT(MediaAction.NEXT), PREVIOUS(MediaAction.PREVIOUS), PLAY_PAUSE(MediaAction.PLAY_PAUSE),
    SHOW_CAR_INFO, SEND_TO_LONG_BAR, BRING_BACK_TO_MAIN,
}

object WheelKeys {
    /** Vendor wheel codes on the G700 (501-504 seen 2026-11-27, 4 buttons). Ignore other InputManager key traffic. */
    val codes: IntRange = 500..599

    data class Press(val code: Int, val sourceUid: Int?)

    private val down = Regex(
        """I[ /]+InputManager\s*(?:\(\s*(?:([A-Za-z0-9_]+):\s*)?\d+\s*\))?\s*:\s*InputManager\s+onKeyEvent\s+keyCode\s*=\s*(\d{1,4})\s+Action\s*=\s*0\s*""",
    )

    fun parse(line: String): Press? {
        val fields = down.matchEntire(line)?.groupValues ?: return null
        val code = fields[2].toInt().takeIf { it in codes } ?: return null
        val uid = fields[1].let { if (it == "root") 0 else it.toIntOrNull() }
        return Press(code, uid)
    }
}

/** One delivery per code in each 150 ms window, measured on a monotonic clock. */
class WheelKeyDebounce {
    private val deliveredAt = mutableMapOf<Int, Long>()

    fun accepts(code: Int, nowMs: Long): Boolean {
        if (code !in WheelKeys.codes) return false
        val previous = deliveredAt[code]
        if (previous != null && nowMs - previous < 150L) return false
        deliveredAt[code] = nowMs
        return true
    }
}
