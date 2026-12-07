package app.mycar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.core.CloseBlock
import app.mycar.core.ClosePolicy
import app.mycar.core.RunningApp
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.Badge
import app.mycar.ui.components.ButtonKind
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.NoteLine
import app.mycar.ui.components.T
import app.mycar.ui.data.CarApp
import app.mycar.ui.data.CarScreen
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

/** Said wherever closing needs the shell helper and it is off. */
val NEEDS_SHIZUKU_TO_CLOSE = k("Turn on Shizuku to fully close")
val COULD_NOT_CLOSE = k("Could not close the app.")

/** Why a listed app has no Close button, or null for an app Saqr never lists as protected. */
fun closeBlockReason(block: CloseBlock?): String? = when (block) {
    CloseBlock.SHIZUKU -> k("Saqr needs it to move and close apps")
    CloseBlock.SIGN_IN -> k("Closing it signs Google Maps out")
    CloseBlock.SAQR, CloseBlock.SYSTEM -> k("Part of the car's system")
    null -> null
}

/** One line of the Running apps sheet. [blocked] is the reason it cannot be closed, shown greyed. */
data class RunningRow(val packageName: String, val name: String, val app: CarApp?, val screen: CarScreen?, val blocked: String?)

/**
 * What the Running apps sheet lists: the user's apps with a task on one of the car's screens, in
 * screen order. System apps and Saqr are left out. The shell helper and MicroG are listed, greyed,
 * with the reason they stay open.
 */
fun runningRows(running: List<RunningApp>, apps: List<CarApp>, screens: List<CarScreen>): List<RunningRow> {
    val order = screens.map { it.id.value }
    return running.mapNotNull { entry ->
        val block = ClosePolicy.block(entry.packageName, entry.system)
        if (block == CloseBlock.SAQR || block == CloseBlock.SYSTEM) return@mapNotNull null
        val screen = screens.firstOrNull { it.id.value == entry.displayId } ?: return@mapNotNull null
        val app = apps.firstOrNull { it.component.packageName == entry.packageName }
        RunningRow(entry.packageName, app?.name?.en ?: entry.packageName, app, screen, closeBlockReason(block))
    }.sortedWith(compareBy({ order.indexOf(it.screen?.id?.value) }, { it.name.lowercase() }))
}

/** The rows "Close all" may close: everything that is not protected. */
fun closable(rows: List<RunningRow>): List<RunningRow> = rows.filter { it.blocked == null }.distinctBy { it.packageName }

/**
 * Bottom sheet: every running app with its screen and a Close button. [rows] is null while the list
 * loads. Without the helper ([canClose] false) the list still shows, with the reason nothing closes.
 */
@Composable
fun BoxScope.RunningAppsSheet(rows: List<RunningRow>?, canClose: Boolean, onDismiss: () -> Unit, onClose: (RunningRow) -> Unit, onCloseAll: (List<RunningRow>) -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    var confirmAll by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
    )
    val shape = RoundedCornerShape(40.dp)
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp).width(1300.dp).clip(shape).background(c.glass)
            .border(2.dp, Color.White.copy(alpha = 0.12f), shape).padding(36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            T(t("Running apps"), Modifier.weight(1f), style = McType.h2.copy(fontSize = 40.sp))
            McButton(t("Done"), onDismiss, icon = McIcon.CHECK)
        }
        if (!canClose) NoteLine(t(NEEDS_SHIZUKU_TO_CLOSE), Modifier.fillMaxWidth(), warn = true)
        when {
            rows == null -> Muted(t("Looking for running apps..."), style = McType.body)
            rows.isEmpty() -> Muted(t("No apps are running."), style = McType.body)
            else -> Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { row ->
                    val name = row.app?.name?.get(lang) ?: row.name
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 104.dp).clip(RoundedCornerShape(24.dp)).background(c.surface2)
                            .alpha(if (row.blocked == null) 1f else 0.55f).padding(horizontal = 22.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (row.app != null) AppIcon(row.app, 76.dp, round = true) else Badge(McIcon.GRID, 76.dp, soft = true)
                        Column(Modifier.weight(1f)) {
                            T(name, style = McType.rowTitle, maxLines = 1)
                            Muted(listOfNotNull(row.screen?.let { t(it.label) }, row.blocked?.let { t(it) }).joinToString(" - "), style = McType.small, maxLines = 1)
                        }
                        if (row.blocked == null) {
                            val label = "${t("Close")} $name"
                            McButton(t("Close"), { onClose(row) }, Modifier.semantics { contentDescription = label }, icon = McIcon.CLOSE, small = true, enabled = canClose)
                        }
                    }
                }
            }
        }
        val all = closable(rows.orEmpty())
        if (canClose && all.size > 1) {
            if (confirmAll) {
                // Asked first: closing everything drops what each app was doing.
                NoteLine("${t("Close all running apps?")} (${all.size})", Modifier.fillMaxWidth(), warn = true)
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    McButton(t("Cancel"), { confirmAll = false }, Modifier.weight(1f), kind = ButtonKind.Primary)
                    McButton(t("Yes, close all"), { confirmAll = false; onCloseAll(all) }, Modifier.weight(1f), icon = McIcon.CLOSE, kind = ButtonKind.Danger)
                }
            } else {
                McButton(t("Close all"), { confirmAll = true }, Modifier.fillMaxWidth(), icon = McIcon.CLOSE)
            }
        }
    }
}
