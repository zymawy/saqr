package app.mycar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.core.SceneStep
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.Badge
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.CardTitle
import app.mycar.ui.components.DISABLED_ALPHA
import app.mycar.ui.components.DialogAction
import app.mycar.ui.components.Ic
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McDialog
import app.mycar.ui.components.McField
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.NoteLine
import app.mycar.ui.components.Pill
import app.mycar.ui.components.SegOption
import app.mycar.ui.components.Segmented
import app.mycar.ui.components.T
import app.mycar.ui.components.Tone
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.data.MAX_VOLUME
import app.mycar.ui.data.SceneCard
import app.mycar.ui.data.ScreensState
import app.mycar.ui.data.SoundState
import app.mycar.ui.data.SpeakerZone
import app.mycar.ui.data.isActive
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

/**
 * Speakers per screen, and scenes. The car does not expose audio zones to apps, so the speaker and
 * volume controls show disabled with that reason. Scenes still run; their sound steps are skipped.
 */
@Composable
fun SoundScreen(deps: AppDeps, apps: List<CarApp>, screens: ScreensState) {
    val lang = LocalLang.current
    val toast = LocalToast.current
    val sound by deps.sound.state.collectAsState()
    val scenes by deps.scenes.scenes.collectAsState()
    val blocked = sound.blockedReason
    var adding by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        McCard(Modifier.weight(1f).fillMaxHeight()) {
            CardTitle(t("Where does each screen play sound?"), t("Pick the speakers per screen. The driver keeps navigation voice."))
            if (blocked != null) {
                Spacer(Modifier.height(16.dp))
                NoteLine(t(blocked), Modifier.fillMaxWidth(), warn = true)
            }
            Column(Modifier.padding(top = 20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                screens.screens.forEach { screen ->
                    SoundRow(screen, apps.firstOrNull { it.id == screens.appOn[screen.id] }, sound, blocked == null, deps)
                }
            }
        }
        McCard(Modifier.width(760.dp).fillMaxHeight()) {
            CardTitle(t("Scenes"), t("One tap sets screens and sound together"))
            Column(
                Modifier.weight(1f).padding(vertical = 16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (scenes.isEmpty()) Muted(t("No scenes yet. Set up your screens, then add one."), style = McType.body)
                scenes.forEach { card ->
                    SceneBox(
                        card, apps, screens, sound,
                        onActivate = { runScene(deps, card, lang, toast) },
                        onDelete = { deps.scenes.delete(card.id) },
                    )
                }
            }
            McButton(t("Add scene"), { adding = true }, Modifier.fillMaxWidth(), icon = McIcon.PLUS, kind = ButtonKind.Primary)
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        val fallback = t("My scene")
        McDialog(
            t("New scene"), { adding = false },
            listOf(
                DialogAction(t("Cancel")),
                DialogAction(t("Save scene"), ButtonKind.Primary, McIcon.CHECK) {
                    val saved = name.trim().ifEmpty { fallback }
                    deps.scenes.saveCurrent(saved)
                    toast("${tr("Scene saved", lang)}: $saved")
                },
            ),
        ) {
            Muted(t("Saves what is on each screen and where the sound plays right now."), style = McType.body)
            McField(name, { name = it }, Modifier.fillMaxWidth(), t("Scene name, for example Desert camp"))
        }
    }
}

@Composable
private fun SoundRow(screen: CarScreen, app: CarApp?, sound: SoundState, enabled: Boolean, deps: AppDeps) {
    val c = Mc.colors
    val lang = LocalLang.current
    val toast = LocalToast.current
    val zone = sound.zones[screen.id] ?: SpeakerZone.FRONT
    val volume = sound.volumes[screen.id] ?: 0
    val screenName = t(screen.label)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 150.dp).clip(RoundedCornerShape(26.dp)).background(c.surface2).padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.width(330.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Ic(McIcon.TV, 52.dp)
            Column {
                T(screenName, style = McType.rowTitle, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (app != null) AppIcon(app, 30.dp)
                    Muted(app?.name?.get(lang) ?: t("Idle"), style = McType.small, maxLines = 1)
                }
            }
        }
        Segmented(
            SpeakerZone.entries.map { SegOption(t(it.short), it.icon) },
            zone.ordinal,
            { index ->
                val picked = SpeakerZone.entries[index]
                deps.sound.setZone(screen.id, picked)
                toast("${tr(screen.label, lang)}: ${tr(picked.long, lang)}")
            },
            enabled = enabled,
            background = c.bg,
            label = "${t("Speakers for")} $screenName",
        )
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Ic(McIcon.SPEAKER, 40.dp, tint = if (enabled) c.text else c.muted)
            val label = "${t("Volume")} $screenName"
            Slider(
                volume.toFloat(), { deps.sound.setVolume(screen.id, it.toInt()) },
                Modifier.weight(1f).semantics { contentDescription = label },
                enabled = enabled,
                valueRange = 0f..MAX_VOLUME.toFloat(),
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.line),
            )
            T(volume.toString(), Modifier.width(50.dp), style = McType.rowTitle, align = TextAlign.Center, color = if (enabled) c.text else c.muted)
        }
    }
}

@Composable
private fun SceneBox(card: SceneCard, apps: List<CarApp>, screens: ScreensState, sound: SoundState, onActivate: () -> Unit, onDelete: () -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    val active = card.scene.isActive(screens, sound)
    val shape = RoundedCornerShape(26.dp)
    fun screenName(id: app.mycar.core.ScreenId) = tr(screens.screens.firstOrNull { it.id == id }?.label ?: "Display ${id.value}", lang)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface2).border(3.dp, if (active) c.accent else Color.Transparent, shape).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(card.icon, 76.dp)
            T(card.name.get(lang), Modifier.weight(1f), style = McType.h2.copy(fontSize = 38.sp), maxLines = 1)
            if (active) Pill(t("Active"), icon = McIcon.CHECK, tone = Tone.Accent)
        }
        card.scene.steps.forEach { step ->
            val blockedStep = step is SceneStep.Audio && sound.blockedReason != null
            val (icon, text) = when (step) {
                is SceneStep.Launch -> McIcon.TV to "${screenName(step.screen)}: ${apps.firstOrNull { it.component == step.app }?.name?.get(lang) ?: step.app.packageName}"
                is SceneStep.Mirror -> McIcon.MIRROR to "${tr("Mirror Main to", lang)} ${screenName(step.to)}"
                is SceneStep.Audio -> McIcon.SPEAKER to "${tr("Sound", lang)} ${screenName(step.screen)}: ${tr(SpeakerZone.entries.getOrElse(step.zone) { SpeakerZone.FRONT }.long, lang)}"
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Ic(icon, 30.dp, tint = c.muted.copy(alpha = if (blockedStep) DISABLED_ALPHA else 1f))
                Muted(if (blockedStep) "$text - ${t("not available")}" else text, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            McButton(t("Activate"), onActivate, icon = McIcon.PLAY, kind = ButtonKind.Primary, small = true)
            if (!card.builtin) McButton(t("Delete"), onDelete, icon = McIcon.TRASH, small = true)
        }
    }
}
