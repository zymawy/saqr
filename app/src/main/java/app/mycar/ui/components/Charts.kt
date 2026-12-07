package app.mycar.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McType
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Charts are drawn in physical coordinates and do not mirror in Arabic, as in the mockup. */
private fun DrawScope.text(tm: TextMeasurer, s: String, style: TextStyle, x: Float, y: Float, alignX: Float) {
    val layout = tm.measure(s, style, maxLines = 1)
    drawText(layout, topLeft = Offset((x - layout.size.width * alignX).coerceAtLeast(0f), (y - layout.size.height).coerceAtLeast(0f)))
}

@Composable
fun BarChart(
    values: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    highlight: Int = -1,
    description: String = "",
    fmt: (Double) -> String = { it.roundToInt().toString() },
) {
    val c = Mc.colors
    val tm = rememberTextMeasurer()
    val labelStyle = McType.sub.copy(color = c.muted)
    val valueStyle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.text)
    Canvas(modifier.semantics { contentDescription = description }) {
        if (values.isEmpty()) return@Canvas
        val top = 46.dp.toPx()
        val bottom = 56.dp.toPx()
        val plot = size.height - top - bottom
        val slot = size.width / values.size
        val max = (values.max() * 1.12).coerceAtLeast(1.0)
        for (k in 0..3) {
            val y = top + plot * k / 3
            drawLine(c.line, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        }
        val radius = CornerRadius(12.dp.toPx())
        values.forEachIndexed { i, v ->
            val barHeight = (v / max).toFloat() * plot
            val x = i * slot + slot * 0.18f
            val y = size.height - bottom - barHeight
            val barSize = Size(slot * 0.64f, barHeight)
            if (i == highlight) {
                drawRoundRect(c.accent, Offset(x, y), barSize, radius)
            } else {
                drawRoundRect(c.surface2, Offset(x, y), barSize, radius)
                drawRoundRect(c.muted, Offset(x, y), barSize, radius, style = Stroke(2.dp.toPx()))
            }
            val mid = x + slot * 0.32f
            text(tm, fmt(v), valueStyle, mid, y - 8.dp.toPx(), 0.5f)
            text(tm, labels.getOrElse(i) { "" }, labelStyle, mid, size.height - 8.dp.toPx(), 0.5f)
        }
    }
}

/** Line with a soft fill over evenly spaced samples. */
@Composable
fun AreaChart(values: List<Double>, modifier: Modifier = Modifier, max: Double? = null, xLabel: String = "", description: String = "") {
    val c = Mc.colors
    val tm = rememberTextMeasurer()
    val labelStyle = McType.sub.copy(color = c.muted)
    Canvas(modifier.semantics { contentDescription = description }) {
        if (values.size < 2) return@Canvas
        val left = 70.dp.toPx()
        val top = 24.dp.toPx()
        val bottom = 54.dp.toPx()
        val right = 10.dp.toPx()
        val top0 = (max ?: (ceil(values.max() / 20) * 20)).coerceAtLeast(1.0)
        fun x(i: Int) = left + i.toFloat() / (values.size - 1) * (size.width - left - right)
        fun y(v: Double) = top + (1 - v / top0).toFloat() * (size.height - top - bottom)
        for (k in 0..3) {
            val v = top0 * k / 3
            drawLine(c.line, Offset(left, y(v)), Offset(size.width, y(v)), 2.dp.toPx())
            text(tm, v.roundToInt().toString(), labelStyle, 0f, y(v) + 16.dp.toPx(), 0f)
        }
        val line = Path().apply {
            values.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(x(values.size - 1), y(0.0))
            lineTo(left, y(0.0))
            close()
        }
        drawPath(area, c.accent.copy(alpha = 0.22f))
        drawPath(line, c.accent, style = Stroke(5.dp.toPx(), join = StrokeJoin.Round))
        text(tm, xLabel, labelStyle, size.width, size.height - 4.dp.toPx(), 1f)
    }
}
