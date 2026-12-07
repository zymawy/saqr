package app.mycar.wiring

import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every app icon comes out as the same circle, whatever shape the app ships. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppIconsTest {
    @Test
    fun `a square legacy icon and an adaptive icon are both cut to one circle of the asked size`() {
        val legacy = circularIcon(ColorDrawable(Color.RED), 144)
        val adaptive = circularIcon(AdaptiveIconDrawable(ColorDrawable(Color.BLUE), ColorDrawable(Color.TRANSPARENT)), 144)
        for (icon in listOf(legacy, adaptive)) {
            assertEquals(144, icon.width)
            assertEquals(144, icon.height)
            listOf(0 to 0, 143 to 0, 0 to 143, 143 to 143).forEach { (x, y) -> assertEquals(0, Color.alpha(icon.getPixel(x, y)), "corner $x,$y") }
            assertEquals(255, Color.alpha(icon.getPixel(72, 2)))
        }
        // The legacy square sits smaller on the disc; the adaptive layer fills the circle.
        assertEquals(Color.RED, legacy.getPixel(72, 72))
        assertEquals(false, legacy.getPixel(72, 6) == Color.RED)
        assertEquals(Color.BLUE, adaptive.getPixel(72, 6))
    }

    @Test
    fun `a dark icon gets the light disc, and every icon keeps 3 to 1 against its disc`() {
        // Black on the dark disc would vanish; red reads on it.
        assertEquals(LIGHT_DISC, circularIcon(ColorDrawable(Color.BLACK), 144).getPixel(72, 6))
        assertEquals(LIGHT_DISC, circularIcon(ColorDrawable(Color.rgb(40, 30, 10)), 144).getPixel(72, 6))
        assertEquals(DARK_DISC, circularIcon(ColorDrawable(Color.RED), 144).getPixel(72, 6))
        assertEquals(DARK_DISC, circularIcon(ColorDrawable(Color.WHITE), 144).getPixel(72, 6))
        for (grey in 0..255) {
            val icon = luminance(Color.rgb(grey, grey, grey))
            assertTrue(contrast(icon, luminance(discFor(icon))) >= MIN_ICON_CONTRAST, "grey $grey")
        }
        assertEquals(21.0, contrast(luminance(Color.WHITE), luminance(Color.BLACK)), 0.01)
    }
}
