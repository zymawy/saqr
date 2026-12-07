package app.mycar.ui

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
import app.mycar.core.RunningApp
import app.mycar.ui.components.LocalToast
import app.mycar.ui.data.AppDeps
import app.mycar.ui.data.CarApp
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.tr
import kotlinx.coroutines.launch

/**
 * The Running apps sheet inside Saqr. The list comes from the shell helper; without it Saqr shows the
 * apps it knows are on each screen, which it then cannot close.
 */
@Composable
fun BoxScope.RunningAppsHost(deps: AppDeps, apps: List<CarApp>, onDismiss: () -> Unit) {
    val lang = LocalLang.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val screens by deps.screens.state.collectAsState()
    var rows by remember { mutableStateOf<List<RunningRow>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val canClose = deps.screens.canBringToMain
    LaunchedEffect(reload, screens.appOn) {
        val known = screens.appOn.map { (screen, id) -> RunningApp(apps.firstOrNull { it.id == id }?.component?.packageName ?: id, screen.value, visible = true, system = false) }
        rows = runningRows(deps.screens.runningApps() ?: known, apps, screens.screens)
    }
    RunningAppsSheet(
        rows, canClose, onDismiss,
        onClose = { row ->
            scope.launch {
                val failure = deps.screens.closeApp(row.packageName)
                toast(failure?.let { tr(it, lang) } ?: "${tr("Closed", lang)} ${row.app?.name?.get(lang) ?: row.name}")
                reload++
            }
        },
        onCloseAll = { all ->
            scope.launch {
                val failed = all.count { deps.screens.closeApp(it.packageName) != null }
                toast(if (failed == 0) "${tr("Closed", lang)} ${all.size}" else tr(COULD_NOT_CLOSE, lang))
                reload++
            }
        },
    )
}
