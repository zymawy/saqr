package app.mycar.ui

import app.mycar.ui.menu.Glass
import app.mycar.ui.menu.GlassMode
import app.mycar.ui.menu.PixelRect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The shader-free parts of the liquid glass. */
class GlassTest {
    @Test
    fun `glass refracts with a picture, frosts without one, and is never left undrawn`() {
        assertEquals(GlassMode.REFRACT, Glass.mode(hasFrame = true, shaderWorks = true))
        assertEquals(GlassMode.FROSTED, Glass.mode(hasFrame = false, shaderWorks = true))
        assertEquals(GlassMode.FLAT, Glass.mode(hasFrame = true, shaderWorks = false))
        assertEquals(GlassMode.FLAT, Glass.mode(hasFrame = false, shaderWorks = false))
    }

    @Test
    fun `each button samples the part of the reduced picture that lies behind it`() {
        // A 96 px button at (400, 800) on a 2560-wide screen, picture kept at a quarter size.
        assertEquals(PixelRect(100f, 200f, 24f, 24f), Glass.crop(400f, 800f, 96f, frameWidth = 640, screenWidth = 2560))
        assertEquals(PixelRect(0f, 0f, 36f, 36f), Glass.crop(0f, 0f, 144f, 640, 2560))
        assertEquals(PixelRect(400f, 800f, 96f, 96f), Glass.crop(400f, 800f, 96f, 2560, 2560))
    }

    @Test
    fun `the blur keeps a flat picture flat, spreads a dot evenly and keeps it opaque`() {
        val w = 40
        val h = 30
        val flat = IntArray(w * h) { 0xFF336699.toInt() }
        Glass.blur(flat, w, h)
        assertTrue(flat.all { it == 0xFF336699.toInt() })

        val dot = IntArray(w * h) { 0xFF000000.toInt() }
        dot[15 * w + 20] = 0xFFFFFFFF.toInt()
        Glass.blur(dot, w, h)
        fun red(x: Int, y: Int) = dot[y * w + x] shr 16 and 0xFF
        assertTrue(dot.all { it ushr 24 == 0xFF })
        assertTrue(red(20, 15) < 40, "the dot is spread out")
        assertTrue(red(20, 15) >= red(24, 15) && red(24, 15) >= red(30, 15))
        assertEquals(red(16, 15), red(24, 15))
        assertEquals(red(20, 11), red(20, 19))
        assertEquals(0, red(0, 0))
    }
}
