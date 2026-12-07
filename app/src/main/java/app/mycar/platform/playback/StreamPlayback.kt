package app.mycar.platform.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.io.IOException

@OptIn(UnstableApi::class)
internal fun createStreamPlayer(context: Context): ExoPlayer {
    val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(false)
    val https = ResolvingDataSource.Factory(http) { spec ->
        val uri = StreamLink.httpsUri(spec.uri.toString()) ?: throw IOException("HTTPS media URI required")
        // Android's HTTP stack expects a lowercase scheme.
        spec.withUri(uri.toASCIIString().toUri().normalizeScheme())
    }
    return ExoPlayer.Builder(context.applicationContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(https))
        .setAudioAttributes(AudioAttributes.DEFAULT, true)
        .build()
}

internal fun ExoPlayer.playStream(link: StreamLink) {
    val item = MediaItem.Builder()
        .setUri(link.uri.toASCIIString().toUri().normalizeScheme())
        .setMimeType(link.format.mimeType)
        .build()
    setMediaItem(item)
    prepare()
    play()
}
