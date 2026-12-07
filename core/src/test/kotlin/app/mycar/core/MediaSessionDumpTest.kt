package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MediaSessionDumpTest {
    @Test
    fun choosesTheMediaButtonSessionForTheRequestedUser() {
        val dump = """
            MEDIA SESSION SERVICE (dumpsys media_session)
            Global priority session is null
            User Records:
             Record for full_user=10
              Media button session is com.other.player/MediaSession (userId=10)
             Record for full_user=0
              Media button session is org.smarttube.stable/SmartTube Playback (userId=0)
              Sessions Stack - have 2 sessions:
                package=com.other.stopped
        """.trimIndent()
        assertEquals("org.smarttube.stable", MediaSessionDump.activePackage(dump, 0))
        assertEquals("com.other.player", MediaSessionDump.activePackage(dump, 10))
        assertNull(MediaSessionDump.activePackage(dump, 20))
    }

    @Test
    fun prefersAnActiveGlobalSessionButIgnoresAnInactiveOrMissingOne() {
        val dump = """
            Global priority session is com.android.telecom/Audio (userId=0)
              active=true
            User Records:
              Media button session is org.smarttube.stable/Playback (userId=0)
        """.trimIndent()
        assertEquals("com.android.telecom", MediaSessionDump.activePackage(dump, 0))
        assertEquals("org.smarttube.stable", MediaSessionDump.activePackage(dump.replace("active=true", "active=false"), 0))
        assertNull(MediaSessionDump.activePackage("Media button session is null", 0))
    }
}
