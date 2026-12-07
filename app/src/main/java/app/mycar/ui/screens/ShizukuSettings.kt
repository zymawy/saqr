package app.mycar.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.mycar.core.GestureSendTargets
import app.mycar.core.ShizukuStartFailure
import app.mycar.core.ShizukuStartStatus
import app.mycar.core.SwipeDirection
import app.mycar.platform.shell.GestureMonitorStatus
import app.mycar.platform.shell.ShizukuControls
import app.mycar.platform.shell.ShizukuStatus
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.Pill
import app.mycar.ui.components.T
import app.mycar.ui.components.Tone
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.Screens
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t

@Composable
internal fun ShizukuSettingsCard(shizuku: ShizukuControls) {
    val status by shizuku.status.collectAsState()
    val start = shizuku.startupStatus.collectAsState().value
    val gesture by shizuku.gestureStatus.collectAsState()
    SettingsCard("Shizuku") {
        SettingRow(t("Status")) {
            T(when {
                status != ShizukuStatus.NOT_RUNNING -> t("Running")
                start == ShizukuStartStatus.Starting -> t("Starting")
                start == ShizukuStartStatus.ApprovalRequired -> t("Needs one-time approval")
                start is ShizukuStartStatus.Failed -> t("Failed")
                else -> t("Not running")
            })
            if (status == ShizukuStatus.NOT_ALLOWED) {
                McButton(t("Request permission"), shizuku::requestPermission)
            } else if (status == ShizukuStatus.NOT_RUNNING && start != ShizukuStartStatus.Starting) {
                McButton(t("Start Shizuku"), shizuku::retryStartup)
            }
        }
        if (status == ShizukuStatus.NOT_ALLOWED) Muted(t("Not allowed"))
        if (status == ShizukuStatus.NOT_RUNNING) {
            Muted(t("In the USB debugging prompt, tick Always allow, then tap Allow."))
            if (start is ShizukuStartStatus.Failed) Muted(t(start.reason.label))
        }
        if (gesture == GestureMonitorStatus.UNSUPPORTED) Muted(t("Gesture not supported by this car."))
    }
}

private val ShizukuStartFailure.label: String get() = when (this) {
    ShizukuStartFailure.PACKAGE_MISSING -> k("Shizuku is not installed.")
    ShizukuStartFailure.SIGNER_UNRECOGNIZED -> k("This Shizuku install has an unrecognized signature.")
    ShizukuStartFailure.KEY_UNAVAILABLE -> k("Saqr could not open its private debugging key.")
    ShizukuStartFailure.ADB_UNAVAILABLE -> k("The car's local debugging connection is unavailable.")
    ShizukuStartFailure.INVALID_PACKAGE_PATH -> k("Saqr could not find the installed Shizuku starter.")
    ShizukuStartFailure.START_REJECTED -> k("The Shizuku starter did not finish successfully.")
    ShizukuStartFailure.BINDER_UNAVAILABLE -> k("Shizuku did not connect in time.")
    ShizukuStartFailure.SERVICE_UNAVAILABLE -> k("Android could not run Shizuku startup.")
}

/** The two-finger swipe on the main screen: which way sends the app in front to which screen, and whether it is working. */
@Composable
internal fun GesturesCard(deps: AppDeps) {
    val note by deps.systemNav.gestureNote.collectAsState()
    val screens by deps.screens.state.collectAsState()
    val targets = remember { GestureSendTargets() }
    SettingsCard(t("Gestures"), t("Swipe with two fingers on the main screen to move the app in front.")) {
        SettingRow(t("Status")) {
            val problem = note
            if (problem == null) Pill(t("Working"), icon = McIcon.CHECK, tone = Tone.Good) else Muted(t(problem))
        }
        listOf(SwipeDirection.UP to k("Swipe up"), SwipeDirection.DOWN to k("Swipe down"), SwipeDirection.LEFT to k("Swipe left"), SwipeDirection.RIGHT to k("Swipe right")).forEach { (direction, label) ->
            val target = targets.screenFor(direction)
            val screen = screens.screens.firstOrNull { it.id == target }
            SettingRow(t(label)) {
                T(if (target == Screens.MAIN) t("Back to Main") else screen?.let { t(it.label) } ?: "${t("Screen")} ${target.value}")
                if (screen == null) Muted(t("not available"))
            }
        }
    }
}
