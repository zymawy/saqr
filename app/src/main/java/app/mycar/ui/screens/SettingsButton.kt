package app.mycar.ui.screens

import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.mycar.ui.menu.IdleFade
import kotlin.math.roundToInt
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import app.mycar.ui.menu.ButtonFace
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mycar.ui.components.Badge
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.DialogAction
import app.mycar.ui.components.Divider
import app.mycar.ui.components.Ic
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McDialog
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.McSwitch
import app.mycar.ui.components.Muted
import app.mycar.ui.components.NoteLine
import app.mycar.ui.components.Pill
import app.mycar.ui.components.SegOption
import app.mycar.ui.components.Segmented
import app.mycar.ui.components.T
import app.mycar.ui.components.Tone
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.Corner
import app.mycar.ui.data.DEFAULT_HIDE_SPEED_KMH
import app.mycar.ui.data.Settings
import app.mycar.ui.data.ShowMethod
import app.mycar.ui.data.SystemToggle
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

private const val SPEED_STEP_KMH = 10
private val SPEED_RANGE = 20..200

/** A titled switch line with an optional hint or reason under the title. */
@Composable
private fun SwitchLine(icon: McIcon, title: String, hint: String?, on: Boolean, enabled: Boolean = true, warn: Boolean = false, onToggle: () -> Unit) {
    Row(Modifier.heightIn(min = 96.dp).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Badge(icon, 64.dp, soft = true)
        Column(Modifier.weight(1f)) {
            T(title, style = McType.bodyBold)
            if (hint != null) Muted(hint, style = McType.small.copy(color = if (warn) Mc.colors.warn else Mc.colors.muted))
        }
        McSwitch(on, title, onToggle, enabled = enabled)
    }
}

/** Where the floating button shows, how it comes back after hiding, and when it hides on its own. */
@Composable
internal fun FloatingButtonCard(deps: AppDeps, onHide: () -> Unit) {
    val lang = LocalLang.current
    val fmt = LocalFmt.current
    val toast = LocalToast.current
    val button by deps.button.state.collectAsState()
    val accessibility by deps.systemNav.accessibilityEnabled.collectAsState()
    LaunchedEffect(Unit) { deps.systemNav.refresh() }
    val photo by deps.button.image.collectAsState()
    val scope = rememberCoroutineScope()
    val noPicker = tr("No photo picker on this system", lang)
    // The middle of the picked photo becomes the round button; a copy is kept in the app's own files.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { deps.button.setImage(uri)?.let { toast(tr(it, lang)) } }
    }
    val pick = {
        try {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            toast(noPicker)
        }
    }

    SettingsCard(t("Floating button"), t("Hiding it always asks first. These bring it back.")) {
        if (button.hidden) {
            McButton(t("Show the Saqr button"), deps.button::show, Modifier.fillMaxWidth(), icon = McIcon.CHECK, kind = ButtonKind.Primary)
        } else {
            // Asks first: the sheet names every way to bring the button back.
            McButton(t("Hide button"), onHide, Modifier.fillMaxWidth(), icon = McIcon.HIDE)
        }
        SwitchLine(McIcon.WINDOW, t("Show over other apps"), t("Needs the draw over apps permission"), button.overApps) {
            deps.button.setOverApps(!button.overApps)?.let { toast(tr(it, lang)) }
        }
        Row(Modifier.heightIn(min = 96.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(McIcon.IMAGE, 64.dp, soft = true)
            T(t("Button image"), Modifier.weight(1f), style = McType.bodyBold)
            val faces = listOf(ButtonFace.SAQR to t("Saqr mark"), ButtonFace.PHOTO to t("My photo"))
            Segmented(faces.map { SegOption(it.second) }, faces.indexOfFirst { it.first == button.face }, { i ->
                // "My photo" needs a photo first: without one it opens the picker.
                if (faces[i].first == ButtonFace.PHOTO && photo == null) pick() else deps.button.update { it.copy(face = faces[i].first) }
            }, label = t("Button image"))
            McButton(t("Choose image"), pick, icon = McIcon.IMAGE, small = true)
        }
        Row(Modifier.heightIn(min = 96.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(McIcon.BACK, 64.dp, soft = true)
            Column(Modifier.weight(1f)) {
                T(t("Back and Home in other apps"), style = McType.bodyBold)
                Muted(t("Uses the accessibility service. You turn it on in the car's settings."), style = McType.small)
            }
            if (accessibility) {
                Pill(t("Turned on"), icon = McIcon.CHECK, tone = Tone.Good)
            } else {
                McButton(t("Open setup"), { deps.systemNav.openSetup()?.let { toast(tr(it, lang)) } }, small = true)
            }
        }
        Divider()
        T(t("Show with"), Modifier.padding(top = 10.dp), style = McType.rowTitle)
        ShowMethod.entries.forEach { method ->
            val on = method in button.showWith
            val blocked = button.wheelKeyBlockedReason.takeIf { method == ShowMethod.WHEEL_KEY }
            val hint = when {
                method == ShowMethod.NOTIFICATION -> t("Always on, so there is always a way back")
                blocked != null -> t(blocked)
                else -> t(method.hint)
            }
            SwitchLine(method.icon, t(method.title), hint, on, enabled = method != ShowMethod.NOTIFICATION && blocked == null, warn = blocked != null) {
                deps.button.update { it.withMethod(method, !on) }
            }
            if (method == ShowMethod.CORNER_DOUBLE_TAP && on) {
                Segmented(Corner.entries.map { SegOption(t(it.label)) }, button.corner.ordinal, { i -> deps.button.update { it.copy(corner = Corner.entries[i]) } }, label = t("Corner"))
            }
        }
        Divider()
        T(t("Hide on its own"), Modifier.padding(top = 10.dp), style = McType.rowTitle)
        // The collapsed button goes faint after a wait, so it does not sit on top of what the driver is reading.
        Row(Modifier.heightIn(min = 96.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(McIcon.CLOCK, 64.dp, soft = true)
            T(t("Fade after"), Modifier.weight(1f), style = McType.bodyBold)
            Segmented(
                IdleFade.SECONDS_CHOICES.map { SegOption("$it ${t("s")}") }, IdleFade.SECONDS_CHOICES.indexOf(button.idleFadeSeconds),
                { i -> deps.button.update { it.copy(idleFadeSeconds = IdleFade.SECONDS_CHOICES[i]) } }, label = t("Fade after"),
            )
        }
        Row(Modifier.heightIn(min = 96.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(McIcon.SUN, 64.dp, soft = true)
            Column(Modifier.width(420.dp)) {
                T(t("Idle opacity"), style = McType.bodyBold)
                Muted(t("How solid the button is while idle. 100% never fades."), style = McType.small)
            }
            val label = t("Idle opacity")
            val range = IdleFade.OPACITY_RANGE
            Slider(
                button.idleOpacity.toFloat(),
                { v -> deps.button.update { it.copy(idleOpacity = (v / IdleFade.OPACITY_STEP).roundToInt() * IdleFade.OPACITY_STEP) } },
                Modifier.weight(1f).semantics { contentDescription = label },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                steps = (range.last - range.first) / IdleFade.OPACITY_STEP - 1,
                colors = SliderDefaults.colors(thumbColor = Mc.colors.accent, activeTrackColor = Mc.colors.accent, inactiveTrackColor = Mc.colors.line),
            )
            T("${button.idleOpacity}%", Modifier.width(110.dp), style = McType.rowTitle)
        }
        SwitchLine(McIcon.TV, t("Full-screen video"), t("Hides while a video fills the screen"), button.hideOnFullscreenVideo) {
            deps.button.update { it.copy(hideOnFullscreenVideo = !it.hideOnFullscreenVideo) }
        }
        val speed = button.hideAboveKmh
        SwitchLine(McIcon.GAUGE, t("Above a speed"), t("Hides while driving faster than the speed below"), speed != null) {
            deps.button.update { it.copy(hideAboveKmh = if (speed == null) DEFAULT_HIDE_SPEED_KMH else null) }
        }
        if (speed != null) {
            Stepper(
                fmt.speed(speed.toDouble()), "-$SPEED_STEP_KMH", "+$SPEED_STEP_KMH",
                onDown = { deps.button.update { it.copy(hideAboveKmh = (speed - SPEED_STEP_KMH).coerceIn(SPEED_RANGE)) } },
                onUp = { deps.button.update { it.copy(hideAboveKmh = (speed + SPEED_STEP_KMH).coerceIn(SPEED_RANGE)) } },
            )
        }
    }
}

/** System toggles: all off by default. Turning one on asks first and says how to undo it. */
@Composable
internal fun SystemTogglesCard(settings: Settings, set: ((Settings) -> Settings) -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    val toast = LocalToast.current
    var confirming by remember { mutableStateOf<SystemToggle?>(null) }

    SettingsCard(t("System toggles"), t("All off by default. Each one asks you to confirm.")) {
        SystemToggle.entries.forEachIndexed { i, toggle ->
            if (i > 0) Divider()
            val on = toggle in settings.toggles
            Row(Modifier.padding(vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Badge(toggle.icon, 84.dp)
                Column(Modifier.weight(1f)) {
                    T(t(toggle.title), style = McType.rowTitle)
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Ic(McIcon.WARN, 30.dp, tint = c.warn)
                        T(t(toggle.warn), style = McType.small, color = c.warn)
                    }
                }
                McSwitch(on, t(toggle.title), {
                    if (on) {
                        set { it.copy(toggles = it.toggles - toggle) }
                        toast("${tr(toggle.title, lang)}: ${tr("off", lang)}")
                    } else {
                        confirming = toggle
                    }
                })
            }
        }
    }

    confirming?.let { toggle ->
        McDialog(
            "${t("Turn on")} ${t(toggle.title)}?", { confirming = null },
            listOf(
                DialogAction(t("Cancel"), icon = McIcon.CLOSE),
                DialogAction(t("Turn on"), if (toggle.danger) ButtonKind.Danger else ButtonKind.Primary, McIcon.CHECK) {
                    set { it.copy(toggles = it.toggles + toggle) }
                    toast("${tr(toggle.title, lang)}: ${tr("on", lang)}")
                },
            ),
        ) {
            NoteLine(t(toggle.warn), Modifier.fillMaxWidth(), warn = true)
            NoteLine("${t("How to undo")}: ${t(toggle.undo)}", Modifier.fillMaxWidth())
        }
    }
}
