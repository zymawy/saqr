package app.mycar.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mycar.core.WheelAction
import app.mycar.core.WheelKeys
import app.mycar.platform.WheelButtonControls
import app.mycar.platform.WheelLearning
import app.mycar.ui.components.Ic
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.T
import app.mycar.ui.components.label
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t

@Composable
internal fun WheelButtonsCard(controls: WheelButtonControls, actions: Map<Int, WheelAction>, save: (Int, WheelAction) -> Unit) {
    val available by controls.available.collectAsState()
    val learning by controls.learning.collectAsState()
    DisposableEffect(controls) { onDispose(controls::stopLearning) }
    LaunchedEffect(available) { if (!available) controls.stopLearning() }

    SettingsCard(t("Wheel buttons")) {
        val waiting = learning == WheelLearning.Waiting
        McButton(
            t(if (waiting) k("Cancel") else k("Learn")),
            if (waiting) controls::stopLearning else controls::learn,
            enabled = available,
        )
        when (val state = learning) {
            WheelLearning.Idle -> if (!available) Muted(t("Wheel detection is unavailable."))
            WheelLearning.Waiting -> Muted(t("Press a wheel button."))
            is WheelLearning.Learned -> T(t("Detected button %d").format(state.code))
        }
        WheelKeys.codes.forEach { code ->
            SettingRow(t("Button %d").format(code)) {
                WheelActionMenu(actions[code] ?: WheelAction.NONE) { save(code, it) }
            }
        }
    }
}

@Composable
private fun WheelActionMenu(selected: WheelAction, save: (WheelAction) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        McButton(t(selected.label), { open = true }, icon = McIcon.CHEV, small = true)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            WheelAction.entries.forEach { choice ->
                DropdownMenuItem(
                    text = { T(t(choice.label)) },
                    onClick = {
                        open = false
                        save(choice)
                    },
                    modifier = Modifier.heightIn(min = 64.dp),
                    leadingIcon = if (choice == selected) ({ Ic(McIcon.CHECK, 26.dp) }) else null,
                )
            }
        }
    }
}

private val WheelAction.label: String get() = media?.label ?: when (this) {
    WheelAction.SHOW_CAR_INFO -> k("Show car info")
    WheelAction.SEND_TO_LONG_BAR -> k("Send to long bar")
    WheelAction.BRING_BACK_TO_MAIN -> k("Bring back to Main")
    else -> k("None")
}
