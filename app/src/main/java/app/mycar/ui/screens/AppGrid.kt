package app.mycar.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.ui.Route
import app.mycar.ui.components.AppIcon
import app.mycar.ui.components.Ic
import app.mycar.ui.components.IconTile
import app.mycar.ui.components.McButton
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.T
import app.mycar.ui.components.pressScale
import app.mycar.ui.data.CarApp
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.t
import app.mycar.ui.i18n.tr
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

private val TOOLS = Route.TABS - Route.HOME

/** Case-insensitive match on either language's name. A blank query matches everything. */
fun matchesQuery(en: String, ar: String, query: String): Boolean {
    val q = query.trim().lowercase()
    return q.isEmpty() || en.lowercase().contains(q) || ar.contains(q)
}

/** Full-screen, searchable app grid. Slides in from the physical left edge in every language. */
@Composable
fun AppGrid(open: Boolean, apps: List<CarApp>, appName: String, onClose: () -> Unit, onTool: (Route) -> Unit, onApp: (CarApp) -> Unit) {
    val direction = LocalLayoutDirection.current
    val bounce = spring<androidx.compose.ui.unit.IntOffset>(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        AnimatedVisibility(open, enter = slideInHorizontally(bounce) { -it }, exit = slideOutHorizontally { -it }) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) { GridContent(apps, appName, onClose, onTool, onApp) }
        }
    }
}

@Composable
private fun GridContent(apps: List<CarApp>, appName: String, onClose: () -> Unit, onTool: (Route) -> Unit, onApp: (CarApp) -> Unit) {
    val c = Mc.colors
    val lang = LocalLang.current
    var query by remember { mutableStateOf("") }
    val tools = TOOLS.filter { matchesQuery(it.title, tr(it.title, Lang.AR), query) }
    val shown = apps.filter { it.installed && matchesQuery(it.name.en, it.name.ar, query) }

    Column(
        // Swallow taps so nothing under the grid reacts.
        Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.96f)).clickable(remember { MutableInteractionSource() }, null) {}
            .padding(horizontal = 70.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.spacedBy(30.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchBox(query, { query = it }, Modifier.weight(1f))
            McButton(t("Close"), onClose, icon = McIcon.CLOSE)
        }
        if (tools.isEmpty() && shown.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(top = 200.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Ic(McIcon.SEARCH, 80.dp)
                T(t("No apps match"), style = McType.h1.copy(fontSize = 40.sp))
                Muted(t("Try another name"), style = McType.body)
            }
            return@Column
        }
        LazyVerticalGrid(GridCells.Adaptive(240.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            if (tools.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Muted(appName, style = McType.bodyBold) }
                items(tools, key = { it.name }) { tool ->
                    Tile(t(tool.title), null, { onTool(tool) }) { IconTile(tool.icon, c.accent, 132.dp, ink = c.accentInk) }
                }
            }
            if (shown.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Muted(t("Apps"), style = McType.bodyBold) }
                items(shown, key = { it.id }) { app ->
                    Tile(app.name.get(lang), if (app.system) t("System") else null, { onApp(app) }) { AppIcon(app, 132.dp) }
                }
            }
        }
    }
}

@Composable
private fun Tile(name: String, note: String?, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.pressScale(interaction).heightIn(min = 220.dp).clip(RoundedCornerShape(30.dp))
            .clickable(interaction, null, role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        T(name, style = McType.label, maxLines = 2, align = TextAlign.Center)
        if (note != null) Muted(note, style = McType.tiny)
    }
}

@Composable
private fun SearchBox(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Mc.colors
    val shape = RoundedCornerShape(30.dp)
    var focused by remember { mutableStateOf(false) }
    val label = t("Search apps")
    Row(
        modifier.heightIn(min = 96.dp).clip(shape).background(c.surface).border(2.dp, if (focused) c.accent else c.line, shape).padding(horizontal = 34.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ic(McIcon.SEARCH)
        BasicTextField(
            query, onChange,
            Modifier.weight(1f).onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label },
            textStyle = McType.body.copy(fontSize = 36.sp, color = c.text),
            singleLine = true,
            cursorBrush = SolidColor(c.accent),
            decorationBox = { inner ->
                if (query.isEmpty()) Muted(label, style = McType.body.copy(fontSize = 36.sp), maxLines = 1)
                inner()
            },
        )
    }
}
