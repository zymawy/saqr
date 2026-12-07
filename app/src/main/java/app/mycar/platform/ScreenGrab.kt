package app.mycar.platform

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.view.Display
import androidx.core.graphics.scale
import app.mycar.ui.menu.Glass
import app.mycar.ui.menu.GlassBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** One picture of the main display for the glass buttons, reduced and blurred. Nothing is kept or stored. */
internal object ScreenGrab {
    /** Longer than this and the cluster is fully open already; the frosted look stays instead. */
    private const val TIMEOUT_MS = 600L

    /**
     * Null when the accessibility service is off, the car refuses, or it takes too long. The service
     * takes the picture, so no screen-sharing session is started and mirroring is left alone.
     */
    suspend fun backdrop(service: AccessibilityService?): GlassBackdrop? {
        service ?: return null
        val shot = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine<AccessibilityService.ScreenshotResult?> { waiting ->
                val callback = object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) = waiting.resume(result)
                    override fun onFailure(errorCode: Int) = waiting.resume(null)
                }
                try {
                    service.takeScreenshot(Display.DEFAULT_DISPLAY, service.mainExecutor, callback)
                } catch (_: RuntimeException) {
                    waiting.resume(null)
                }
            }
        } ?: return null
        return withContext(Dispatchers.Default) {
            val buffer = shot.hardwareBuffer
            try {
                val full = Bitmap.wrapHardwareBuffer(buffer, shot.colorSpace) ?: return@withContext null
                val width = (full.width / Glass.DOWNSCALE).coerceAtLeast(1)
                val height = (full.height / Glass.DOWNSCALE).coerceAtLeast(1)
                // Software copy at a quarter size: small enough to blur on the CPU in a few milliseconds.
                val small = full.copy(Bitmap.Config.ARGB_8888, false).scale(width, height)
                val pixels = IntArray(width * height).also { small.getPixels(it, 0, width, 0, 0, width, height) }
                Glass.blur(pixels, width, height)
                GlassBackdrop(Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888), full.width)
            } catch (_: RuntimeException) {
                null
            } finally {
                buffer.close()
            }
        }
    }
}
