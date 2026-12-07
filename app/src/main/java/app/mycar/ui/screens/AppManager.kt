package app.mycar.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.Badge
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.CardTitle
import app.mycar.ui.components.DialogAction
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McDialog
import app.mycar.ui.components.McField
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.NoteLine
import app.mycar.ui.components.Pill
import app.mycar.ui.components.T
import app.mycar.ui.components.Tone
import app.mycar.ui.components.pressScale
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.InstallState
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Only https links can be downloaded; anything else is refused before a request is made. */
fun isDownloadUrl(text: String): Boolean = Regex("""https://[^\s/]+\.[^\s/]+/\S*""").matches(text.trim())

/**
 * Sideloaded apps: install from a file (USB stick), a URL or the phone, and uninstall.
 * Every install stops at the APK's fingerprint and waits for the user. System apps are never listed.
 */
@Composable
fun AppManagerScreen(deps: AppDeps, apps: List<CarApp>, onOpen: (CarApp) -> Unit, onMove: (CarApp) -> Unit) {
    val lang = LocalLang.current
    val scope = rememberCoroutineScope()
    val state by deps.installer.state.collectAsState()
    val installed = apps.filter { it.installed && !it.system }
    var askUrl by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<CarApp?>(null) }
    // The running fetch, kept so Cancel can stop a download or a phone upload.
    var job by remember { mutableStateOf<Job?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let { uri -> job = scope.launch { deps.installer.prepareFromUri(uri) } }
    }
    val idle = state is InstallState.Idle

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            SourceCard(McIcon.USB, t("Install from USB"), t("Pick an APK file on a USB stick"), idle, Modifier.weight(1f)) {
                // Some head units ship without a file picker; the failure then shows in the install dialog.
                runCatching { picker.launch(deps.installer.documentPickerIntent()) }
            }
            SourceCard(McIcon.LINK, t("Install from URL"), t("Paste a direct download link"), idle, Modifier.weight(1f)) { askUrl = true }
            SourceCard(McIcon.QR, t("Send from phone"), t("Scan a QR code, upload over Wi-Fi"), idle, Modifier.weight(1f)) {
                job = scope.launch { deps.installer.receiveFromPhone() }
            }
        }
        McCard(Modifier.weight(1f).fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                CardTitle(
                    "${t("Installed apps")} (${installed.size})",
                    t("Only apps you sideloaded. System apps are never listed or touched."), Modifier.weight(1f),
                )
                val updates = installed.count { it.updateTo != null }
                if (updates > 0) Pill("$updates ${t("updates available")}", tone = Tone.Accent)
            }
            Column(Modifier.padding(top = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (installed.isEmpty()) Muted(t("No sideloaded apps yet."), style = McType.body)
                installed.forEach { app -> AppRow(app, idle, onOpen = { onOpen(app) }, onMove = { onMove(app) }) { removing = app } }
            }
        }
    }

    if (askUrl) {
        var url by remember { mutableStateOf("https://") }
        McDialog(
            t("Install from URL"), { askUrl = false },
            listOf(
                DialogAction(t("Cancel")),
                DialogAction(t("Download"), ButtonKind.Primary, McIcon.DOWNLOAD, enabled = isDownloadUrl(url)) {
                    job = scope.launch { deps.installer.download(url.trim()) }
                },
            ),
        ) {
            McField(url, { url = it }, Modifier.fillMaxWidth(), label = "URL", ltr = true)
            NoteLine(t("Only https links. You see the file's fingerprint and confirm before anything installs."), Modifier.fillMaxWidth())
        }
    }

    removing?.let { app ->
        McDialog(
            "${t("Uninstall")} ${app.name.get(lang)}?", { removing = null },
            listOf(
                DialogAction(t("Cancel")),
                DialogAction(t("Uninstall"), ButtonKind.Danger, McIcon.TRASH) {
                    scope.launch { deps.installer.uninstall(app.id) }
                },
            ),
        ) {
            NoteLine(t("The app and its data are removed from the car."), Modifier.fillMaxWidth(), warn = true)
            NoteLine(t("To undo: install it again from USB, URL or your phone. A backup on USB restores its settings."), Modifier.fillMaxWidth())
        }
    }

    InstallDialog(deps, state, apps, onCancel = { job?.cancel() })
}

@Composable
private fun SourceCard(icon: McIcon, title: String, sub: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Mc.colors
    val shape = RoundedCornerShape(30.dp)
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier.pressScale(interaction, 0.97f).heightIn(min = 150.dp).clip(shape)
            .background(c.surface).border(2.dp, c.line, shape)
            .clickable(interaction, null, enabled, role = Role.Button, onClick = onClick).padding(horizontal = 30.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(26.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(icon, 104.dp)
        Column {
            T(title, style = McType.h2, maxLines = 1)
            Muted(sub, maxLines = 2)
        }
    }
}

/**
 * One installed app. Tapping the row opens it on Main, the same way a favourite does. Uninstall sits
 * behind "more", so the destructive action is never the nearest button.
 */
@Composable
private fun AppRow(app: CarApp, enabled: Boolean, onOpen: () -> Unit, onMove: () -> Unit, onUninstall: () -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    val name = app.name.get(lang)
    var more by remember { mutableStateOf(false) }
    val open = "${t("Open")} $name"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 116.dp).clip(RoundedCornerShape(24.dp)).background(c.surface2)
            .clickable(role = Role.Button, onClickLabel = open, onClick = onOpen).padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app, 84.dp)
        Column(Modifier.weight(1f)) {
            T(name, style = McType.rowTitle, maxLines = 1)
            val details = listOfNotNull(
                app.version.takeIf { it.isNotEmpty() }?.let { "${t("Version")} $it" },
                app.sizeMb.takeIf { it > 0 }?.let { "$it MB" },
                app.source.takeIf { it.isNotEmpty() }?.let { "${t("From")} ${t(it)}" },
            )
            Muted(details.joinToString(" - "), style = McType.small, maxLines = 1)
        }
        // ponytail: the update check is not built yet, so a newer version is shown but has no button.
        app.updateTo?.let { Pill("${t("Update")} $it", icon = McIcon.REFRESH, tone = Tone.Accent) }
        McButton(t("Open"), onOpen, Modifier.semantics { contentDescription = open }, icon = McIcon.PLAY, kind = ButtonKind.Primary, small = true)
        val move = "${t("Move to...")} $name"
        McButton(t("Move to..."), onMove, Modifier.semantics { contentDescription = move }, icon = McIcon.SEND, small = true)
        if (more) {
            val label = "${t("Uninstall")} $name"
            McButton(t("Uninstall"), onUninstall, Modifier.semantics { contentDescription = label }, icon = McIcon.TRASH, kind = ButtonKind.Danger, small = true, enabled = enabled)
        }
        val moreLabel = "${t("More for")} $name"
        McButton("...", { more = !more }, Modifier.semantics { contentDescription = moreLabel }, small = true)
    }
}
