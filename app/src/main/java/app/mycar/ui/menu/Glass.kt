package app.mycar.ui.menu

/** How a glass button is drawn, best first. */
enum class GlassMode {
    /** Refracts a blurred picture of what is on screen behind it. */
    REFRACT,

    /** No picture of the screen: a frosted, see-through pane drawn by the shader alone. */
    FROSTED,

    /** No shader either: a plain see-through fill. Never black. */
    FLAT,
}

/** A rectangle in pixels. */
data class PixelRect(val left: Float, val top: Float, val width: Float, val height: Float)

/** Shader-free parts of the liquid glass: what to draw with, where to sample, and the blur. */
object Glass {
    /** The screen picture is kept at a quarter of its size: it is only ever shown blurred. */
    const val DOWNSCALE = 4
    const val BLUR_RADIUS = 6
    private const val BLUR_PASSES = 2

    fun mode(hasFrame: Boolean, shaderWorks: Boolean): GlassMode = when {
        !shaderWorks -> GlassMode.FLAT
        hasFrame -> GlassMode.REFRACT
        else -> GlassMode.FROSTED
    }

    /**
     * The part of the reduced screen picture that lies behind a button. [left] and [top] are the
     * button's corner on the screen in pixels, [frameWidth] the picture's width, [screenWidth] the screen's.
     */
    fun crop(left: Float, top: Float, size: Float, frameWidth: Int, screenWidth: Int): PixelRect {
        val scale = frameWidth.toFloat() / screenWidth
        return PixelRect(left * scale, top * scale, size * scale, size * scale)
    }

    /**
     * Blurs ARGB pixels in place with a box blur run twice each way, which is close to a gaussian and
     * takes one pass over the picture per run whatever the radius.
     */
    fun blur(pixels: IntArray, width: Int, height: Int, radius: Int = BLUR_RADIUS) {
        require(pixels.size == width * height) { "Pixel count does not match the size" }
        if (radius <= 0 || width == 0 || height == 0) return
        val line = IntArray(maxOf(width, height))
        repeat(BLUR_PASSES) {
            for (y in 0 until height) boxLine(pixels, y * width, 1, width, radius, line)
            for (x in 0 until width) boxLine(pixels, x, width, height, radius, line)
        }
    }

    /** One line of a box blur with a sliding window; pixels past either end repeat the edge pixel. */
    private fun boxLine(pixels: IntArray, start: Int, step: Int, count: Int, radius: Int, line: IntArray) {
        for (i in 0 until count) line[i] = pixels[start + i * step]
        val window = 2 * radius + 1
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val p = line[i.coerceIn(0, count - 1)]
            a += p ushr 24
            r += p shr 16 and 0xFF
            g += p shr 8 and 0xFF
            b += p and 0xFF
        }
        for (i in 0 until count) {
            pixels[start + i * step] = (a / window shl 24) or (r / window shl 16) or (g / window shl 8) or (b / window)
            val out = line[(i - radius).coerceIn(0, count - 1)]
            val into = line[(i + radius + 1).coerceIn(0, count - 1)]
            a += (into ushr 24) - (out ushr 24)
            r += (into shr 16 and 0xFF) - (out shr 16 and 0xFF)
            g += (into shr 8 and 0xFF) - (out shr 8 and 0xFF)
            b += (into and 0xFF) - (out and 0xFF)
        }
    }
}
