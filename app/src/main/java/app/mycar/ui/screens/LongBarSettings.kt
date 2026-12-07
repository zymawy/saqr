package app.mycar.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.mycar.core.LongBarRegion
import app.mycar.core.LongBarAlignment
import app.mycar.core.LongBarRegions
import app.mycar.core.LongBarZoom
import app.mycar.ui.components.SegOption
import app.mycar.ui.components.Segmented
import app.mycar.ui.components.T
import app.mycar.ui.i18n.t
import app.mycar.ui.theme.Mc
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun LongBarSettingsCard(
    saved: LongBarRegion,
    zoom: LongBarZoom,
    preview: (LongBarRegion?) -> Unit,
    save: (LongBarRegion) -> Unit,
    saveZoom: (LongBarZoom) -> Unit,
) {
    var current by remember(saved) { mutableStateOf(saved) }
    DisposableEffect(Unit) { onDispose { preview(null) } }
    var alignmentPreview by remember { mutableIntStateOf(0) }
    LaunchedEffect(alignmentPreview) {
        if (alignmentPreview > 0) {
            delay(700)
            preview(null)
        }
    }

    val finish = {
        preview(null)
        save(current)
    }

    SettingsCard(t("Long bar")) {
        val widthLabel = t("Width (px)")
        val colors = SliderDefaults.colors(thumbColor = Mc.colors.accent, activeTrackColor = Mc.colors.accent)
        SettingRow(t("Alignment")) {
            Segmented(
                listOf(SegOption(t("Left")), SegOption(t("Center")), SegOption(t("Right"))),
                current.alignment.ordinal,
                { index ->
                    val next = current.copy(alignment = LongBarAlignment.entries[index])
                    current = next
                    preview(next)
                    alignmentPreview++
                    save(next)
                },
                label = t("Alignment"),
            )
        }
        T("$widthLabel ${current.width}")
        Slider(
            value = current.width.toFloat(),
            onValueChange = {
                alignmentPreview = 0
                current = LongBarRegions.clamp(current.alignment, it.roundToInt())
                preview(current)
            },
            onValueChangeFinished = finish,
            valueRange = LongBarRegions.minWidth.toFloat()..LongBarRegions.widgetWidth.toFloat(),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = widthLabel },
            colors = colors,
        )
        val zoomLabel = t("Bar zoom")
        SettingRow(zoomLabel) {
            Segmented(
                LongBarZoom.entries.map { SegOption("${it.percent}%") },
                zoom.ordinal,
                { saveZoom(LongBarZoom.entries[it]) },
                label = zoomLabel,
            )
        }
    }
}
