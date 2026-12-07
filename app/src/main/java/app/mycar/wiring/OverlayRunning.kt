package app.mycar.wiring

import android.content.Context
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.mycar.SaqrApplication
import app.mycar.core.ClosePolicy
import app.mycar.platform.NavigationAccessibilityService
import app.mycar.platform.NavigationAction
import app.mycar.ui.COULD_NOT_CLOSE
import app.mycar.ui.NEEDS_SHIZUKU_TO_CLOSE
import app.mycar.ui.RunningAppsSheet
import app.mycar.ui.RunningRow
import app.mycar.ui.closeBlockReason
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.tr
import app.mycar.ui.runningRows
import kotlinx.coroutines.launch

/**
 * The launcher's "Close app": really stops the app in front on Main. Where that cannot be done (no
 * helper, a protected app, nothing in front) it goes Home instead and says why the app is still open.
 */
internal suspend fun closeForegroundApp(app: SaqrApplication, context: Context, lang: Lang, say: (String) -> Unit) {
    val closer = app.appCloser
    val pkg = NavigationAccessibilityService.foregroundPackage
        ?: closer.running()?.firstOrNull { it.displayId == 0 && it.visible && !it.system }?.packageName
    val name = app.appCatalog.apps.value.firstOrNull { it.component.packageName == pkg }?.name?.get(lang) ?: pkg.orEmpty()
    val blocked = pkg?.let { closeBlockReason(ClosePolicy.block(it, system = false, ownPackage = context.packageName)) }
    if (pkg != null && blocked == null && closer.connected && closer.close(pkg)) {
        say("${tr("Closed", lang)} $name")
        return
    }
    NavigationAccessibilityService.perform(context, NavigationAction.HOME)
    when {
        pkg == null -> Unit
        blocked != null -> say("$name: ${tr(blocked, lang)}")
        !closer.connected -> say(tr(NEEDS_SHIZUKU_TO_CLOSE, lang))
        else -> say(tr(COULD_NOT_CLOSE, lang))
    }
}

/** The Running apps sheet drawn in the launcher's window, over whatever app is in front. */
@Composable
internal fun BoxScope.OverlayRunningSheet(app: SaqrApplication, context: Context, lang: Lang, say: (String) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val apps by app.appCatalog.apps.collectAsState()
    var rows by remember { mutableStateOf<List<RunningRow>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) { rows = runningRows(app.appCloser.running().orEmpty(), apps, screensNow(context)) }
    RunningAppsSheet(
        rows, app.appCloser.connected, onDismiss,
        onClose = { row ->
            scope.launch {
                say(if (app.appCloser.close(row.packageName)) "${tr("Closed", lang)} ${row.app?.name?.get(lang) ?: row.name}" else tr(COULD_NOT_CLOSE, lang))
                reload++
            }
        },
        onCloseAll = { all ->
            scope.launch {
                val failed = all.count { !app.appCloser.close(it.packageName) }
                say(if (failed == 0) "${tr("Closed", lang)} ${all.size}" else tr(COULD_NOT_CLOSE, lang))
                reload++
            }
        },
    )
}
