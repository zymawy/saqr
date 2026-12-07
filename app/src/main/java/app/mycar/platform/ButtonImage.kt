package app.mycar.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/** The user's own picture for the floating button: a small square copy kept in the app's files. It is drawn as a circle. */
internal object ButtonImage {
    private const val FILE = "button_image.png"
    private const val SIZE = 256

    private fun file(context: Context) = File(context.filesDir, FILE)

    /** Copies the centre square of the picked image. Call off the main thread. False when it cannot be read. */
    fun save(context: Context, uri: Uri): Boolean = try {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // Decode near the size that is kept: a camera photo is many times larger.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize((minOf(info.size.width, info.size.height) / SIZE).coerceAtLeast(1))
        }
        val side = minOf(decoded.width, decoded.height)
        val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
        val small = Bitmap.createScaledBitmap(square, SIZE, SIZE, true)
        val temporary = File(context.filesDir, "$FILE.tmp")
        temporary.outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
        temporary.renameTo(file(context))
    } catch (_: Exception) {
        false
    }

    fun clear(context: Context) {
        file(context).delete()
    }

    fun load(context: Context): ImageBitmap? = try {
        file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
