package app.mycar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType

/** A dialog button. The dialog closes after [onClick] runs. */
data class DialogAction(
    val label: String,
    val kind: ButtonKind = ButtonKind.Default,
    val icon: McIcon? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit = {},
)

@Composable
fun McDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: List<DialogAction>,
    width: Dp = 1180.dp,
    /** False keeps the dialog open after a button, for dialogs that follow outside state. */
    dismissOnAction: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Mc.colors
    val shape = RoundedCornerShape(36.dp)
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.width(width).heightIn(max = 1200.dp).clip(shape).background(c.surface).border(2.dp, c.line, shape)
                .verticalScroll(rememberScrollState()).padding(44.dp),
        ) {
            T(title, style = McType.h1)
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
            Spacer(Modifier.height(30.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.End)) {
                actions.forEach { action ->
                    McButton(action.label, { action.onClick(); if (dismissOnAction) onDismiss() }, icon = action.icon, kind = action.kind, enabled = action.enabled)
                }
            }
        }
    }
}

/** Text field in the mockup style. [ltr] keeps URLs and numbers left to right in Arabic. */
@Composable
fun McField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String = placeholder,
    ltr: Boolean = false,
    number: Boolean = false,
    keyboardOptions: KeyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
) {
    val c = Mc.colors
    val shape = RoundedCornerShape(20.dp)
    var focused by remember { mutableStateOf(false) }
    val style = McType.body.copy(color = c.text, textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content)
    BasicTextField(
        value, onValueChange,
        modifier.height(80.dp).clip(shape).background(c.surface2).border(2.dp, if (focused) c.accent else c.line, shape)
            .onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label },
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = keyboardOptions,
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 26.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Muted(placeholder, style = McType.body, maxLines = 1)
                inner()
            }
        },
    )
}
