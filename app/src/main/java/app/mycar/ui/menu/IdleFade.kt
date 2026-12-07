package app.mycar.ui.menu

/**
 * When the collapsed launcher button goes faint. It fades after [delayMs] without a touch and is
 * fully solid again the moment it is touched or the cluster opens. Times are any steady clock in
 * milliseconds; this class holds no clock of its own, so it can be tested without waiting.
 */
data class IdleFade(val delayMs: Long, val lastTouchMs: Long = 0L, val open: Boolean = false) {
    /** A finger came down on the button. */
    fun touched(nowMs: Long): IdleFade = copy(lastTouchMs = nowMs)

    /** The cluster opened or closed. Closing counts as a touch: the wait starts over. */
    fun opened(open: Boolean, nowMs: Long): IdleFade = copy(open = open, lastTouchMs = nowMs)

    /** True while the button should be faint. The open cluster's button never is. */
    fun fadedAt(nowMs: Long): Boolean = !open && nowMs - lastTouchMs >= delayMs

    /** How long from now until it fades: zero when it already has, null while open. */
    fun waitFrom(nowMs: Long): Long? = if (open) null else (lastTouchMs + delayMs - nowMs).coerceAtLeast(0L)

    companion object {
        const val DEFAULT_SECONDS = 3
        val SECONDS_CHOICES = listOf(2, 3, 5, 10)
        const val DEFAULT_OPACITY = 35
        val OPACITY_RANGE = 20..100
        const val OPACITY_STEP = 5

        /** How much smaller the faint button is drawn. Its touch target stays above 64 dp. */
        const val IDLE_SCALE = 0.85f

        /** Seconds as saved, pulled to the nearest offered choice. */
        fun seconds(saved: Int): Int = SECONDS_CHOICES.minBy { kotlin.math.abs(it - saved) }

        /** Opacity percent as saved, kept inside the offered range. */
        fun opacity(saved: Int): Int = saved.coerceIn(OPACITY_RANGE.first, OPACITY_RANGE.last)
    }
}
