package app.mycar.platform.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StreamLinkTest {
    @Test
    fun `accepts the test stream and supported direct HTTPS formats`() {
        assertEquals(StreamFormat.HLS, StreamLink.parse(StreamLink.DEMO)?.format)
        val dash = assertNotNull(StreamLink.parse(" HTTPS://example.com/live.MPD?ticket=demo "))
        assertEquals(StreamFormat.DASH, dash.format)
        assertEquals("ticket=demo", dash.uri.rawQuery)
        assertEquals(StreamFormat.MP4, StreamLink.parse("https://example.com/movie.mp4")?.format)
    }

    @Test
    fun `rejects invalid sources and formats`() {
        val root = "https://example.com/"
        listOf(
            "http://example.com/a.m3u8",
            "file:///sdcard/a.mp4",
            "content://local/a.mp4",
            "tdm://play/a.m3u8",
            "https://",
            "https://account:password@example.com/a.mpd",
            "https://example.com/a.mp4#extra",
            "https://example.com:65536/a.mp4",
            "https://example.com:0/a.mp4",
            "https://example.com/index.html?fake=a.m3u8",
            root + "a".repeat(StreamLink.MAX_LENGTH) + ".mp4",
        ).forEach { assertNull(StreamLink.parse(it), it) }
    }

    @Test
    fun `manifest subrequests require HTTPS but do not need a file extension`() {
        assertNotNull(StreamLink.httpsUri("https://example.com/key?token=abc%2Fdef"))
        assertNotNull(StreamLink.httpsUri("https://example.com/segment.ts"))
        assertNull(StreamLink.httpsUri("http://example.com/segment.ts"))
        assertNull(StreamLink.httpsUri("file:///sdcard/segment.ts"))
        assertNull(StreamLink.httpsUri("https://user@example.com/segment.ts"))
    }
}
