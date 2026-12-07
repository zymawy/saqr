package app.mycar.core

enum class InstrumentWindowOrder {
    ABOVE, BELOW, UNKNOWN;

    companion object {
        const val instrumentPackage = "com.autolink.instrument"
        // Escape every literal brace: Android's ICU regex rejects a bare '}' that the JVM accepts.
        private val windowHeader = Regex("""Window #(\d+) Window\{[^}]+\}:""")
        private val displayPattern = Regex("""\bmDisplayId=(\d+)\b""")
        private val instrumentName = Regex("""\bcom\.autolink\.instrument(?:[/\s},]|$)""")

        /** dumpsys window windows numbers visible windows in top-to-bottom traversal order. */
        fun read(dump: String): InstrumentWindowOrder {
            var current: Int? = null
            var overlay: Int? = null
            val instruments = mutableListOf<Int>()
            var name = ""
            var displayId: Int? = null
            var surfaced = false
            var hidden = false
            fun finish() {
                val index = current ?: return
                if (displayId != LongBarRegions.displayId || !surfaced || hidden) return
                if (name.endsWith(" ${LongBarRegions.virtualDisplayName}}:")) overlay = index
                if (instrumentName.containsMatchIn(name)) instruments += index
            }
            for (line in dump.lineSequence().map(String::trim)) {
                val header = windowHeader.matchEntire(line)
                if (header != null) {
                    finish()
                    current = header.groupValues[1].toIntOrNull()
                    name = line
                    displayId = null
                    surfaced = false
                    hidden = false
                } else if (current != null) {
                    displayPattern.find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { displayId = it }
                    if ("mHasSurface=true" in line) surfaced = true
                    if ("mViewVisibility=0x4" in line || "mViewVisibility=0x8" in line ||
                        "isReadyForDisplay()=false" in line) hidden = true
                    if (!instrumentName.containsMatchIn(name) && instrumentName.containsMatchIn(line) &&
                        ("package=" in line || "packageName=" in line)) name += " $line"
                }
            }
            finish()
            val overlayIndex = overlay ?: return UNKNOWN
            if (instruments.isEmpty()) return UNKNOWN
            return if (instruments.min() < overlayIndex) BELOW else ABOVE
        }
    }
}
