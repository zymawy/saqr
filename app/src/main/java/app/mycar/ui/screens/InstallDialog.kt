package app.mycar.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.DialogAction
import app.mycar.ui.components.LocalToast
import app.mycar.ui.components.McDialog
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.NoteLine
import app.mycar.ui.components.Pill
import app.mycar.ui.components.StatLine
import app.mycar.ui.components.T
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.InstallState
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import com.google.zxing.BarcodeFormat
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch

private const val BYTES_PER_MB = 1_048_576.0

/** The SHA-256 in groups of eight, so two people can read it aloud and compare. */
fun fingerprintGroups(sha256: String): String = sha256.chunked(8).joinToString(" ")

/** One dialog that follows the installer: fetching, waiting for the phone, fingerprint, confirmation, result. */
@Composable
internal fun InstallDialog(deps: AppDeps, state: InstallState, apps: List<CarApp>, onCancel: () -> Unit) {
    val lang = LocalLang.current
    val fmt = LocalFmt.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val installer = deps.installer
    fun megabytes(bytes: Long) = "${fmt.n(bytes / BYTES_PER_MB, 1)} MB"

    // Android's own confirmation screen. Coming back from "allow this source" retries the install once.
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if ((installer.state.value as? InstallState.NeedsUser)?.retry == true) scope.launch { installer.installPrepared() }
    }

    LaunchedEffect(state) {
        if (state is InstallState.Success) {
            val app = apps.firstOrNull { it.id == state.packageName }
            val name = app?.name?.get(lang) ?: state.packageName
            if (state.uninstall && app != null) deps.settings.update { it.copy(pins = it.pins.unpin(app.component)) }
            toast("$name ${tr(if (state.uninstall) k("uninstalled") else k("installed"), lang)}")
            installer.discard()
            deps.apps.refresh()
        }
    }

    val cancel = DialogAction(t("Cancel")) { onCancel() }
    val drop = DialogAction(t("Cancel")) { installer.discard() }
    when (state) {
        InstallState.Idle, is InstallState.Success -> Unit
        is InstallState.Progress -> McDialog(t("Getting the file"), onCancel, listOf(cancel), dismissOnAction = false) {
            val total = state.totalBytes
            ProgressLine(if (total != null && total > 0) state.bytes.toFloat() / total else null)
            Muted(if (total != null) "${megabytes(state.bytes)} / ${megabytes(total)}" else megabytes(state.bytes), style = McType.body)
        }
        is InstallState.WaitingForUpload -> McDialog(t("Send an app from your phone"), onCancel, listOf(cancel), width = 1300.dp, dismissOnAction = false) {
            Row(horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                QrCode(state.url, Modifier.size(420.dp))
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    listOf(
                        t("Scan the code with your phone camera."), t("Pick an APK file on the phone."), t("It uploads over Wi-Fi. You confirm on the car."),
                    ).forEachIndexed { i, step ->
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(56.dp).clip(CircleShape).background(Mc.colors.accent), contentAlignment = Alignment.Center) {
                                T("${i + 1}", style = McType.bodyBold, color = Mc.colors.accentInk)
                            }
                            T(step, style = McType.rowTitle)
                        }
                    }
                    Pill(state.url, icon = McIcon.WIFI)
                }
            }
        }
        is InstallState.Ready -> McDialog(
            "${t("Install")} ${state.apk.fileName}?", { installer.discard() },
            listOf(drop, DialogAction(t("Install"), ButtonKind.Primary, McIcon.DOWNLOAD) { scope.launch { installer.installPrepared() } }),
            dismissOnAction = false,
        ) {
            StatLine(t("Package"), state.apk.packageName, first = true)
            StatLine(t("Size"), megabytes(state.apk.byteCount))
            Muted(t("SHA-256 fingerprint"))
            T(fingerprintGroups(state.apk.sha256), style = McType.rowTitle.copy(textDirection = TextDirection.Ltr))
            NoteLine(t("Compare the fingerprint with the one the app's source publishes. Install only if they match."), Modifier.fillMaxWidth())
        }
        is InstallState.Applying -> McDialog(t(if (state.uninstall) k("Uninstalling") else k("Installing")), {}, emptyList(), dismissOnAction = false) {
            ProgressLine(null)
            Muted(t("Android is working on it."), style = McType.body)
        }
        is InstallState.NeedsUser -> McDialog(
            t("Android needs your confirmation"), { installer.discard() },
            listOf(drop, DialogAction(t("Continue"), ButtonKind.Primary, McIcon.CHECK) { runCatching { confirm.launch(state.intent) } }),
            dismissOnAction = false,
        ) {
            val text = if (state.retry) k("Allow Saqr to install apps on the next screen, then come back.") else k("Confirm on Android's own screen.")
            NoteLine(t(text), Modifier.fillMaxWidth())
        }
        is InstallState.Failure -> McDialog(t("Could not finish"), { installer.discard() }, listOf(DialogAction(t("Close")) { installer.discard() }), dismissOnAction = false) {
            NoteLine(t(state.reason), Modifier.fillMaxWidth(), warn = true)
        }
    }
}

/** Bar that fills to [fraction], or sits full and dimmed when the size is unknown. */
@Composable
private fun ProgressLine(fraction: Float?) {
    val c = Mc.colors
    Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2)) {
        Box(Modifier.fillMaxWidth((fraction ?: 1f).coerceIn(0f, 1f)).fillMaxHeight().background(c.accent.copy(alpha = if (fraction == null) 0.4f else 1f)))
    }
}

/** Encodes [text] as a QR matrix, or null when it cannot be encoded. */
fun qrMatrix(text: String): BitMatrix? = try {
    QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
} catch (_: WriterException) {
    null
}

@Composable
private fun QrCode(text: String, modifier: Modifier = Modifier) {
    val matrix = remember(text) { qrMatrix(text) }
    val label = t("QR code")
    Canvas(modifier.semantics { contentDescription = label }) {
        drawRoundRect(Color.White, size = size, cornerRadius = CornerRadius(20.dp.toPx()))
        if (matrix == null) return@Canvas
        val cell = size.width / matrix.width
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            // Half a pixel of overlap hides hairlines between cells.
            if (matrix[x, y]) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}
