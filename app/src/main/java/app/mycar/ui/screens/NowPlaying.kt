package app.mycar.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.mycar.core.MediaAction
import app.mycar.ui.components.Ic
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.MEDIA_FAILED
import app.mycar.ui.components.MEDIA_NEEDS_SHIZUKU
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.T
import app.mycar.ui.components.icon
import app.mycar.ui.components.label
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.MediaControls
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun NowPlaying(media: MediaControls, apps: List<CarApp>, modifier: Modifier = Modifier) {
    val connected by media.mediaConnected.collectAsState()
    val packageName by produceState<String?>(null, media, connected) {
        value = null
        while (connected) {
            value = media.nowPlayingPackage()
            delay(4_000)
        }
    }
    val app = apps.firstOrNull { it.component.packageName == packageName }
    val context = LocalContext.current
    val packages = context.packageManager
    val fallback by produceState<Pair<String, ImageBitmap>?>(null, packageName, app?.image) {
        value = null
        if (app?.image == null) packageName?.let { name ->
            withContext(Dispatchers.IO) {
                runCatching { packages.getApplicationIcon(name).toBitmap(96, 96).asImageBitmap() }.getOrNull()
            }?.let { value = name to it }
        }
    }
    val scope = rememberCoroutineScope()
    val toast = LocalToast.current
    val lang = LocalLang.current
    val shape = RoundedCornerShape(30.dp)
    // Home uses design units. Convert 64 physical dp to those units for real touch targets.
    val screenDensity = LocalResources.current.displayMetrics.density
    val buttonSize = with(LocalDensity.current) { (64 * screenDensity).toDp() }
    Row(
        modifier.fillMaxWidth().clip(shape).background(Mc.colors.surface).padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = app?.image ?: fallback?.takeIf { it.first == packageName }?.second
        if (icon == null) Ic(McIcon.MUSIC, 44.dp, tint = Mc.colors.muted)
        else Image(icon, null, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f)) {
            T(t("Now playing"), style = McType.rowTitle, maxLines = 1)
            val subtitle = if (connected) app?.name?.get(lang) else t(MEDIA_NEEDS_SHIZUKU)
            if (subtitle != null) Muted(subtitle, style = McType.small, maxLines = 1)
        }
        listOf(MediaAction.PREVIOUS, MediaAction.PLAY_PAUSE, MediaAction.NEXT).forEach { action ->
            val label = t(action.label)
            IconButton(
                onClick = { scope.launch { if (!media.dispatchMedia(action)) toast(tr(MEDIA_FAILED, lang)) } },
                modifier = Modifier.size(buttonSize).semantics { contentDescription = label },
                enabled = connected,
            ) {
                Ic(action.icon, 36.dp, tint = if (connected) Mc.colors.text else Mc.colors.muted)
            }
        }
    }
}
