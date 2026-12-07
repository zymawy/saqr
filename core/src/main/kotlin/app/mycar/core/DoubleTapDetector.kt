package app.mycar.core

class DoubleTapDetector(private val timeoutMs: Long) {
    init {
        require(timeoutMs > 0) { "Double-tap timeout must be positive" }
    }

    private var lastTapMs = -1L
    private var firstTapMs: Long? = null

    /** Supplies tap times from a monotonic clock. A successful pair consumes both taps. */
    fun tap(timestampMs: Long): Boolean {
        if (timestampMs <= lastTapMs) return false
        lastTapMs = timestampMs

        val first = firstTapMs
        if (first != null && timestampMs - first <= timeoutMs) {
            firstTapMs = null
            return true
        }

        firstTapMs = timestampMs
        return false
    }
}
