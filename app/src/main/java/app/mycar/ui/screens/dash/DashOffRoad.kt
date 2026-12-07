package app.mycar.ui.screens.dash

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import app.mycar.ui.components.McCard
import app.mycar.ui.components.McIcon
import app.mycar.ui.components.Muted
import app.mycar.ui.components.Pill
import app.mycar.ui.components.T
import app.mycar.ui.components.Tone
import app.mycar.ui.data.CarSnapshot
import app.mycar.ui.format.LocalFmt
import app.mycar.ui.format.NO_READING
import app.mycar.ui.i18n.LocalLang
import app.mycar.ui.i18n.k
import app.mycar.ui.i18n.t
import app.mycar.ui.theme.Mc
import app.mycar.ui.theme.McColors
import app.mycar.ui.theme.McType
import kotlin.math.abs

const val STEEP_ROLL_DEG = 15
const val STEEP_PITCH_DEG = 20

/** True when either angle is past the caution limit. Unknown angles never count as steep. */
fun isSteep(pitchDeg: Int?, rollDeg: Int?): Boolean = abs(rollDeg ?: 0) > STEEP_ROLL_DEG || abs(pitchDeg ?: 0) > STEEP_PITCH_DEG

/** Pitch, roll, altitude and drive mode, when the car shares them. */
@Composable
internal fun OffRoadTab(car: CarSnapshot) {
    val fmt = LocalFmt.current
    val lang = LocalLang.current
    val off = car.offRoad
    val known = off.pitchDeg != null || off.rollDeg != null
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        McCard(Modifier.weight(1.6f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(t("Tilt"), Modifier.weight(1f), style = McType.h2)
                when {
                    !known -> Muted(t(NOT_SHARED), style = McType.small)
                    isSteep(off.pitchDeg, off.rollDeg) -> Pill(t("Steep, drive slowly"), tone = Tone.Warn)
                    else -> Pill(t("Within safe range"), tone = Tone.Good)
                }
            }
            Row(Modifier.weight(1f).padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                TiltView(off.rollDeg, t("Roll"), fromBehind = true, Modifier.weight(1f))
                TiltView(off.pitchDeg?.let { -it }, t("Pitch"), fromBehind = false, Modifier.weight(1f), shown = off.pitchDeg)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(26.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                Metric(McIcon.MOUNTAIN, off.altitudeM?.let { "${fmt.n(it.toDouble())} ${t("m")}" } ?: NO_READING, t("Altitude"), off.altitudeM?.let { k("Live") to Tone.Good }, Modifier.weight(1f).fillMaxHeight())
                Metric(McIcon.GAUGE, off.driveMode ?: NO_READING, t("4WD mode"), off.driveMode?.let { k("Live") to Tone.Good }, Modifier.weight(1f).fillMaxHeight())
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                val lock = off.diffLock
                Metric(McIcon.LOCK, lock?.let { if (it) t("Locked") else t("Off") } ?: NO_READING, t("Rear differential lock"), lock?.let { k("Live") to Tone.Good }, Modifier.weight(1f).fillMaxHeight())
                Metric(McIcon.ROUTE, off.heading?.get(lang) ?: NO_READING, t("Heading"), off.heading?.let { k("Live") to Tone.Good }, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun TiltView(angleDeg: Int?, label: String, fromBehind: Boolean, modifier: Modifier = Modifier, shown: Int? = angleDeg) {
    val c = Mc.colors
    val angle by animateFloatAsState((angleDeg ?: 0).toFloat(), spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "tilt")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val u = minOf(size.width / 400f, size.height / 300f)
            val left = (size.width - 400 * u) / 2
            val ground = size.height - 50 * u
            drawLine(c.line, Offset(0f, ground), Offset(size.width, ground), 4 * u)
            rotate(angle, Offset(left + 200 * u, ground)) { if (fromBehind) carFromBehind(c, u, left, ground) else carFromSide(c, u, left, ground) }
        }
        T(shown?.let { "${if (it > 0) "+" else ""}$it°" } ?: NO_READING, style = McType.hero.copy(fontSize = McType.hero.fontSize * 0.875f), maxLines = 1)
        Muted(label, style = McType.body)
        Spacer(Modifier.padding(bottom = 10.dp))
    }
}

private fun DrawScope.outlined(c: McColors, u: Float, x: Float, y: Float, w: Float, h: Float, r: Float) {
    drawRoundRect(c.surface2, Offset(x, y), Size(w, h), CornerRadius(r))
    drawRoundRect(c.muted, Offset(x, y), Size(w, h), CornerRadius(r), style = Stroke(4 * u))
}

private fun DrawScope.carFromBehind(c: McColors, u: Float, left: Float, ground: Float) {
    val y = ground - 250 * u
    outlined(c, u, left + 125 * u, y + 80 * u, 150 * u, 50 * u, 14 * u)
    outlined(c, u, left + 100 * u, y + 110 * u, 200 * u, 110 * u, 26 * u)
    drawRoundRect(c.muted, Offset(left + 92 * u, y + 212 * u), Size(40 * u, 40 * u), CornerRadius(10 * u))
    drawRoundRect(c.muted, Offset(left + 268 * u, y + 212 * u), Size(40 * u, 40 * u), CornerRadius(10 * u))
}

private fun DrawScope.carFromSide(c: McColors, u: Float, left: Float, ground: Float) {
    val y = ground - 250 * u
    val cabin = Path().apply {
        moveTo(left + 110 * u, y + 130 * u)
        lineTo(left + 130 * u, y + 80 * u)
        lineTo(left + 280 * u, y + 80 * u)
        lineTo(left + 310 * u, y + 130 * u)
        close()
    }
    drawPath(cabin, c.surface2)
    drawPath(cabin, c.muted, style = Stroke(4 * u))
    outlined(c, u, left + 40 * u, y + 130 * u, 320 * u, 90 * u, 30 * u)
    drawCircle(c.muted, 28 * u, Offset(left + 105 * u, y + 226 * u))
    drawCircle(c.muted, 28 * u, Offset(left + 295 * u, y + 226 * u))
}
