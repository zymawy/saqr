package app.mycar.core

data class EvdevTouchDevice(val path: String, val x: EvdevAxis, val y: EvdevAxis)

object EvdevTouchDevices {
    private const val QVM_TOUCH = "QVM virtio-input (touchscreen)"
    private val geteventHeader = Regex("""add device \d+: (/dev/input/event\d+)""")
    private val hubHeader = Regex("""(\d+): (.+)""")
    private val readerHeader = Regex("""Device \d+: (.+)""")
    private val hubIds = Regex("""EventHub Devices:\s*\[([^]]*)]""")
    private val viewport = Regex("""(?:\bdisplayId\s*[=:]\s*|\bDisplayViewport\[id=)(-?\d+)""", RegexOption.IGNORE_CASE)
    private val range = Regex("""\bmin\s+(-?\d+),\s*max\s+(-?\d+)""")

    fun main(getevent: String, dump: String, width: Int, height: Int): EvdevTouchDevice? {
        val devices = blocks(getevent, geteventHeader).mapNotNull { (header, text) ->
            if (text.none { it.startsWith("name:") && it.substringAfter(':').trim() == "\"$QVM_TOUCH\"" } ||
                text.none { "ABS_MT_TRACKING_ID" in it }) return@mapNotNull null
            val slots = axis(text, "ABS_MT_SLOT") ?: return@mapNotNull null
            if (slots.min != 0 || slots.max !in 1 until EvdevTouchFrames.MAX_SLOTS) return@mapNotNull null
            val x = axis(text, "ABS_MT_POSITION_X") ?: return@mapNotNull null
            val y = axis(text, "ABS_MT_POSITION_Y") ?: return@mapNotNull null
            EvdevTouchDevice(header.groupValues[1], x, y)
        }
        val paths = blocks(dump.substringAfter("Event Hub State:", "").substringBefore("Input Reader State"), hubHeader)
            .filter { (header, _) -> header.groupValues[2] == QVM_TOUCH }
            .mapNotNull { (header, lines) ->
                val path = lines.singleOrNull { it.startsWith("Path: /dev/input/event") }?.substringAfter("Path: ")
                    ?: return@mapNotNull null
                header.groupValues[1] to path
            }.toMap()
        val readers = blocks(dump.substringAfter("Input Reader State", "").substringBefore("Input Dispatcher State"), readerHeader)
        val associations = readers.filter { (header, _) -> header.groupValues[1] == QVM_TOUCH }
            .flatMap { (_, lines) ->
                val ids = hubIds.matchEntire(lines.firstOrNull { it.startsWith("EventHub Devices:") }.orEmpty())
                    ?.groupValues?.get(1)?.trim()?.split(Regex("""\s+""")).orEmpty()
                val displayIds = lines.filter { it.contains("viewport", ignoreCase = true) }
                    .flatMap { viewport.findAll(it).map { match -> match.groupValues[1] }.toList() }.distinct()
                ids.mapNotNull { id -> paths[id]?.let { path -> path to displayIds } }
            }.toMap()
        val associated = devices.filter { associations[it.path] == listOf("0") }
        if (associated.isNotEmpty()) return associated.singleOrNull()
        // An axis-size match is only usable if unique and no viewport assigns it to another display.
        return devices.filter {
            associations[it.path].isNullOrEmpty() &&
                it.x.span in (width.toLong() - 1)..width.toLong() &&
                it.y.span in (height.toLong() - 1)..height.toLong()
        }.singleOrNull()
    }

    private fun axis(lines: List<String>, label: String): EvdevAxis? {
        val line = lines.firstOrNull { label in it } ?: return null
        val values = range.find(line)?.groupValues ?: return null
        val min = values[1].toIntOrNull() ?: return null
        val max = values[2].toIntOrNull() ?: return null
        return EvdevAxis(min, max).takeIf { it.span > 0 }
    }

    private fun blocks(input: String, pattern: Regex): List<Pair<MatchResult, List<String>>> = buildList {
        var header: MatchResult? = null
        val lines = mutableListOf<String>()
        for (line in input.lineSequence().map(String::trim)) {
            val match = pattern.matchEntire(line)
            if (match == null) {
                if (header != null) lines += line
            } else {
                header?.let { add(it to lines.toList()) }
                header = match
                lines.clear()
            }
        }
        header?.let { add(it to lines.toList()) }
    }
}
