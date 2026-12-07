package app.mycar.platform.playback

import java.net.URI
import java.util.Locale

internal enum class StreamFormat(val mimeType: String) {
    HLS("application/x-mpegURL"),
    DASH("application/dash+xml"),
    MP4("video/mp4"),
}

internal data class StreamLink(val uri: URI, val format: StreamFormat) {
    companion object {
        const val MAX_LENGTH = 4096
        const val DEMO = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_ts/master.m3u8"

        fun parse(value: String): StreamLink? {
            val text = value.trim()
            if (text.length !in 1..MAX_LENGTH) return null
            val uri = httpsUri(text) ?: return null
            val format = when (uri.path.substringAfterLast('.').lowercase(Locale.ROOT)) {
                "m3u8" -> StreamFormat.HLS
                "mpd" -> StreamFormat.DASH
                "mp4" -> StreamFormat.MP4
                else -> return null
            }
            return StreamLink(uri, format)
        }

        /** Manifest and segment requests can have paths without file extensions. */
        fun httpsUri(value: String): URI? {
            val uri = runCatching { URI(value) }.getOrNull() ?: return null
            return uri.takeIf {
                uri.scheme.equals("https", ignoreCase = true) && uri.host != null &&
                    uri.rawUserInfo == null && uri.rawFragment == null &&
                    (uri.port == -1 || uri.port in 1..65535)
            }
        }
    }
}
