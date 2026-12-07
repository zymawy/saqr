package app.mycar.core

enum class InstrumentWidgets(val status: Int) { SHOW(0), HIDE(2) }

class MiddleStripState {
    var packageName: String? = null
        private set
    private var hiding = false
    private var lastHideMs = 0L

    fun observe(visiblePackage: String?, needsWidgetFallback: Boolean, nowMs: Long): InstrumentWidgets? {
        packageName = visiblePackage
        if (visiblePackage == null || !needsWidgetFallback) {
            val restore = hiding
            hiding = false
            return InstrumentWidgets.SHOW.takeIf { restore }
        }
        if (hiding && nowMs - lastHideMs < REFRESH_MS) return null
        hiding = true
        lastHideMs = nowMs
        return InstrumentWidgets.HIDE
    }

    private companion object {
        const val REFRESH_MS = 30_000L
    }
}
