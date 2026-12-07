package app.mycar.ui.screens.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import app.mycar.platform.playback.StreamLink
import app.mycar.platform.playback.createStreamPlayer
import app.mycar.platform.playback.playStream
import app.mycar.ui.Route
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McField
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.T
import app.mycar.ui.i18n.t
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

@Composable
private fun playerTouchSize(): Dp {
    val screenDensity = LocalResources.current.displayMetrics.density
    return with(LocalDensity.current) { (64 * screenDensity).toDp() }
}

@Composable
internal fun PlayerButton(
    label: String,
    onClick: () -> Unit,
    icon: McIcon? = null,
    kind: ButtonKind = ButtonKind.Default,
    enabled: Boolean = true,
) {
    val size = playerTouchSize()
    McButton(label, onClick, Modifier.heightIn(min = size).widthIn(min = size), icon, kind, enabled = enabled)
}

private data class PlaybackState(
    val hasMedia: Boolean = false,
    val wantsToPlay: Boolean = false,
    val buffering: Boolean = false,
    val ended: Boolean = false,
    val failed: Boolean = false,
)

@OptIn(UnstableApi::class)
@Composable
internal fun PlayerScreen() {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember(context) { createStreamPlayer(context) }
    var playback by remember(player) { mutableStateOf(PlaybackState()) }
    var text by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }

    DisposableEffect(player, lifecycle) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                playback = PlaybackState(
                    hasMedia = player.currentMediaItem != null,
                    wantsToPlay = player.playWhenReady,
                    buffering = player.playbackState == Player.STATE_BUFFERING,
                    ended = player.playbackState == Player.STATE_ENDED,
                    failed = player.playerError != null,
                )
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    val playLink: (String) -> Unit = { input ->
        val link = StreamLink.parse(input)
        invalid = link == null
        if (link != null) {
            focus.clearFocus()
            player.playStream(link)
        }
    }
    val status = when {
        invalid -> t("Enter a direct HTTPS link to an HLS, DASH or MP4 video.")
        playback.failed -> t("Video could not be played")
        playback.buffering -> t("Buffering video")
        playback.ended -> t("Video ended")
        else -> null
    }
    Column(Modifier.fillMaxSize().imePadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        T(t(Route.PLAYER.title), style = McType.h2)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            McField(
                text,
                { value ->
                    if (value.length <= StreamLink.MAX_LENGTH) text = value
                    invalid = value.length > StreamLink.MAX_LENGTH
                },
                Modifier.weight(1f).heightIn(min = playerTouchSize()),
                placeholder = t("HTTPS video link"),
                ltr = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            )
            PlayerButton(t("Play link"), { playLink(text) }, kind = ButtonKind.Primary)
            PlayerButton(t("Play test stream"), { playLink(StreamLink.DEMO) })
        }
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.Black)) {
            if (playback.hasMedia) {
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply { useController = false } },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { it.player = null },
                    update = { it.player = player },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val playing = playback.wantsToPlay && !playback.ended && !playback.failed
            PlayerButton(
                if (playing) t("Pause") else t("Play"),
                {
                    if (playing) {
                        player.pause()
                    } else {
                        if (playback.ended) player.seekToDefaultPosition()
                        if (playback.failed) player.prepare()
                        player.play()
                    }
                },
                enabled = playback.hasMedia,
            )
            PlayerButton(
                t("Stop playback"),
                {
                    player.stop()
                    player.clearMediaItems()
                },
                enabled = playback.hasMedia,
            )
            if (status != null) {
                T(
                    status,
                    Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = McType.body,
                    color = if (invalid || playback.failed) Mc.colors.bad else Mc.colors.muted,
                )
            }
        }
    }
}
