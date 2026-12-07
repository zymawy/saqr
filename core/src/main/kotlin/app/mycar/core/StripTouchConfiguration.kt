package app.mycar.core

/** Reads only display overrides from WindowManager's display dump. */
object StripTouchConfiguration {
    const val mapsPackage = "com.google.android.apps.maps"
    private val displayHeader = Regex("""Display:\s+mDisplayId=(\d+)\b.*""")
    private val density = Regex("""\b(\d+)dpi\b""")

    fun matchesMain(dump: String, stripId: Int): Boolean {
        val main = displayConfiguration(dump, 0) ?: return false
        val strip = displayConfiguration(dump, stripId) ?: return false
        return main == strip
    }

    private fun displayConfiguration(dump: String, expectedId: Int): InputConfiguration? {
        var displayId: Int? = null
        for (line in dump.lineSequence().map(String::trim)) {
            if (line.startsWith("Display:")) {
                displayId = displayHeader.matchEntire(line)?.groupValues?.get(1)?.toIntOrNull()
            } else if (displayId == expectedId && line.startsWith("overrideConfig={")) {
                val config = line.substringBefore("winConfig=")
                val tokens = config.split(' ')
                val dpi = density.find(config)?.groupValues?.get(1)?.toIntOrNull() ?: return null
                val keyboard = tokens.singleOrNull { it.startsWith("-keyb/") || it.startsWith("qwerty/") ||
                    it.startsWith("12key/") } ?: return null
                val navigation = tokens.singleOrNull { it.startsWith("-nav/") || it.startsWith("dpad/") ||
                    it.startsWith("trackball/") || it.startsWith("wheel/") } ?: return null
                if ("finger" !in tokens) return null
                return InputConfiguration(dpi, keyboard, navigation)
            }
        }
        return null
    }

    private data class InputConfiguration(val dpi: Int, val keyboard: String, val navigation: String)
}
