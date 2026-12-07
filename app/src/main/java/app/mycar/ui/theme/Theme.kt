package app.mycar.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colour tokens, one to one with the CSS variables in mockup/css/base.css. */
@Immutable
data class McColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val glass: Color,
    val good: Color,
    val warn: Color,
    val bad: Color,
    val accent: Color,
    val accentInk: Color,
    val dark: Boolean,
)

val DefaultAccent = Color(0xFFE8A33D)
val AccentInk = Color(0xFF1A1204)
val AccentChoices = listOf(0xFFE8A33D, 0xFF2BB3A3, 0xFF4C8DFF, 0xFF5CC15F, 0xFFE5484D, 0xFF9B7BFF)

/** Smallest touch target, in the design units of [DesignCanvas]. */
val MinTouch = 64.dp

fun mcColors(dark: Boolean, accent: Color = DefaultAccent): McColors = if (dark) {
    McColors(
        bg = Color(0xFF0D1015), surface = Color(0xFF171B22), surface2 = Color(0xFF212733), line = Color(0xFF2D3543),
        text = Color(0xFFEEF1F6), muted = Color(0xFFA2ADBD), glass = Color(0xB810141B),
        good = Color(0xFF4CC38A), warn = Color(0xFFF0B429), bad = Color(0xFFEF5B5B),
        accent = accent, accentInk = AccentInk, dark = true,
    )
} else {
    McColors(
        bg = Color(0xFFEDF0F4), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFF1F3F7), line = Color(0xFFD5DBE4),
        text = Color(0xFF14181F), muted = Color(0xFF566274), glass = Color(0xC7FFFFFF),
        good = Color(0xFF188A58), warn = Color(0xFF9A6A00), bad = Color(0xFFC62F35),
        accent = accent, accentInk = AccentInk, dark = false,
    )
}

val LocalMc = staticCompositionLocalOf { mcColors(dark = true) }

object Mc {
    val colors: McColors
        @Composable @ReadOnlyComposable get() = LocalMc.current
}

/** Type scale from the mockup. Sizes are design units, see [DesignCanvas]. */
object McType {
    val body = TextStyle(fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Medium)
    val bodyBold = body.copy(fontWeight = FontWeight.Bold)
    val label = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
    val sub = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Medium)
    val small = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium)
    val tiny = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium)
    val rowTitle = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
    val h2 = TextStyle(fontSize = 36.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold)
    val h1 = TextStyle(fontSize = 46.sp, lineHeight = 58.sp, fontWeight = FontWeight.ExtraBold)
    val big = TextStyle(fontSize = 58.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold)
    val huge = TextStyle(fontSize = 72.sp, lineHeight = 76.sp, fontWeight = FontWeight.ExtraBold)
    val hero = TextStyle(fontSize = 96.sp, lineHeight = 102.sp, fontWeight = FontWeight.ExtraBold)
}

/**
 * Dark is the default (car at night). [rtl] flips text and reading order only; anything tied to the
 * driver side positions itself physically and ignores it.
 */
@Composable
fun McTheme(
    dark: Boolean = true,
    accent: Color = DefaultAccent,
    rtl: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = remember(dark, accent) { mcColors(dark, accent) }
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.accentInk, background = c.bg, onBackground = c.text,
            surface = c.surface, onSurface = c.text, surfaceVariant = c.surface2, onSurfaceVariant = c.muted,
            outline = c.line, error = c.bad,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.accentInk, background = c.bg, onBackground = c.text,
            surface = c.surface, onSurface = c.text, surfaceVariant = c.surface2, onSurfaceVariant = c.muted,
            outline = c.line, error = c.bad,
        )
    }
    val typography = Typography(bodyLarge = McType.body, bodyMedium = McType.sub, titleLarge = McType.h2, labelLarge = McType.label)
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(
            LocalMc provides c,
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalContentColor provides c.text,
            LocalTextStyle provides McType.body,
            LocalMinimumInteractiveComponentSize provides MinTouch,
            content = content,
        )
    }
}

const val DESIGN_WIDTH = 2560f

/**
 * Lays the content out on the mockup's 2560-wide canvas: 1 dp inside equals 1 mockup px.
 * ponytail: the probe did not report the head unit's density, so the approved mockup size is pinned
 * to the screen width. Drop this for plain dp once `wm density` is known and matches.
 */
@Composable
fun DesignCanvas(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val design = Density(density = constraints.maxWidth / DESIGN_WIDTH, fontScale = 1f)
        CompositionLocalProvider(LocalDensity provides design, content = content)
    }
}
