package app.mycar.wiring

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap

/** Discs behind icons that do not fill a circle themselves: dark by default, light under a dark icon. */
internal const val DARK_DISC = 0xFF2A2F3A.toInt()
internal const val LIGHT_DISC = 0xFFE9ECF1.toInt()

/** The least contrast an icon must have against its disc to stay readable. */
internal const val MIN_ICON_CONTRAST = 3.0

/** Side of the small copy an icon is measured on. */
private const val SAMPLE_PX = 32

/** WCAG relative luminance of an opaque colour, 0 for black to 1 for white. */
internal fun luminance(argb: Int): Double {
    fun channel(v: Int): Double {
        val c = v / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * channel(Color.red(argb)) + 0.7152 * channel(Color.green(argb)) + 0.0722 * channel(Color.blue(argb))
}

/** WCAG contrast ratio between two luminances, from 1 (the same) to 21. */
internal fun contrast(a: Double, b: Double): Double = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)

/** The dark disc, unless the icon is too dark to read on it: then the light one. */
internal fun discFor(iconLuminance: Double): Int =
    if (contrast(iconLuminance, luminance(DARK_DISC)) >= MIN_ICON_CONTRAST) DARK_DISC else LIGHT_DISC

/** Mean luminance of what the icon actually draws, ignoring its see-through parts. A blank icon counts as light. */
private fun meanLuminance(icon: Drawable): Double {
    val sample = createBitmap(SAMPLE_PX, SAMPLE_PX)
    icon.setBounds(0, 0, SAMPLE_PX, SAMPLE_PX)
    icon.draw(Canvas(sample))
    val pixels = IntArray(SAMPLE_PX * SAMPLE_PX).also { sample.getPixels(it, 0, SAMPLE_PX, 0, 0, SAMPLE_PX, SAMPLE_PX) }
    val solid = pixels.filter { Color.alpha(it) > 127 }
    return if (solid.isEmpty()) 1.0 else solid.sumOf(::luminance) / solid.size
}

/** An adaptive icon's layers are 108 dp of which the middle 72 dp shows. */
private const val ADAPTIVE_SCALE = 108f / 72f

/** A legacy icon is shrunk until a full square still fits inside the circle. */
private const val LEGACY_SCALE = 0.68f

/**
 * Every app icon as the same circle, [px] across, whatever shape the app ships. Adaptive icons are cut
 * from their own layers; older icons, which bring their own outline, sit smaller on a neutral disc.
 * The disc is dark, or light under an icon too dark to read on a dark one.
 */
internal fun circularIcon(icon: Drawable, px: Int): Bitmap {
    val bitmap = createBitmap(px, px)
    val canvas = Canvas(bitmap)
    canvas.clipPath(Path().apply { addCircle(px / 2f, px / 2f, px / 2f, Path.Direction.CW) })
    fun draw(layer: Drawable?, scale: Float) {
        if (layer == null) return
        val half = (px * scale / 2).toInt()
        layer.setBounds(px / 2 - half, px / 2 - half, px / 2 + half, px / 2 + half)
        layer.draw(canvas)
    }
    if (icon is AdaptiveIconDrawable) {
        // The disc shows only where the icon's own background layer is see-through.
        canvas.drawColor(icon.foreground?.let { discFor(meanLuminance(it)) } ?: DARK_DISC)
        draw(icon.background, ADAPTIVE_SCALE)
        draw(icon.foreground, ADAPTIVE_SCALE)
    } else {
        canvas.drawColor(discFor(meanLuminance(icon)))
        draw(icon, LEGACY_SCALE)
    }
    return bitmap
}
