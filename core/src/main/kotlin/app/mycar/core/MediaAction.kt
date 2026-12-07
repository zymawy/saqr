package app.mycar.core

enum class MediaAction(val shellArgument: String) {
    NEXT("next"), PREVIOUS("previous"), PLAY_PAUSE("play-pause"),
}

/** The session Android selects for media buttons, scoped to the app's user. */
object MediaSessionDump {
    private val session = Regex("""([A-Za-z][A-Za-z0-9_.]*)/.* \(userId=(\d+)\)""")

    fun activePackage(dump: String, userId: Int): String? {
        val global = dump.substringBefore("User Records:")
        if (global.lineSequence().any { it.trim() == "active=true" }) {
            findSession(global, "Global priority session is ", userId)?.let { return it }
        }
        return findSession(dump, "Media button session is ", userId)
    }

    private fun findSession(dump: String, prefix: String, userId: Int): String? = dump.lineSequence()
        .map(String::trim)
        .filter { it.startsWith(prefix) }
        .mapNotNull { session.matchEntire(it.removePrefix(prefix)) }
        .firstOrNull { it.groupValues[2].toIntOrNull() == userId }
        ?.groupValues?.get(1)
}
