package app.mycar.platform

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.view.Gravity
import android.view.Display
import android.view.Surface
import android.view.TextureView
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.annotation.MainThread
import app.mycar.core.LongBarLayout
import app.mycar.core.LongBarRegion
import app.mycar.core.LongBarRegions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** The surface remains transparent until WindowManager places it at the exact pixel bounds. */
@MainThread
internal class MiddleStripWindow(
    context: Context,
    private var layout: LongBarLayout,
    private val onInvalidated: () -> Unit,
) : AutoCloseable {
    private val region get() = layout.region
    private val display = context.longBarDisplay()
    private val overlay = context.createDisplayContext(display)
        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    private val manager = overlay.getSystemService(WindowManager::class.java)
    private val view = TextureView(overlay).apply { isOpaque = true } // opaque: widgets under the app region must not show through
    private val location = IntArray(2)
    private val layoutListener = ViewTreeObserver.OnGlobalLayoutListener(::checkSurface)
    private var attached = false
    private var invalidated = false
    private var surface: Surface? = null
    private var pendingResize: CompletableDeferred<Boolean>? = null
    val ready = CompletableDeferred<Surface?>()

    fun attach() {
        check(display.fitsLongBar() && manager.hasLongBarMetrics())
        view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) = checkSurface()
            override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = checkSurface()
            override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

            override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                invalidate()
                return true
            }
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(layoutListener)
        manager.addView(view, longBarWindowParams(region, LongBarRegions.virtualDisplayName))
        attached = true
    }

    private fun hasValidBounds(): Boolean {
        view.getLocationOnScreen(location)
        val ok = attached && view.isAttachedToWindow && display.fitsLongBar() && manager.hasLongBarMetrics() &&
            region.matchesWindow(location[0], location[1], view.width, view.height)
        if (!ok) android.util.Log.i("SAQR_GESTURE", "strip bounds: attached=$attached win=${view.isAttachedToWindow} " +
            "mode=${display.mode.physicalWidth}x${display.mode.physicalHeight} rot=${display.rotation} " +
            "metrics=${manager.maximumWindowMetrics.bounds} loc=${location[0]},${location[1]} size=${view.width}x${view.height} " +
            "region=${region}")
        return ok
    }

    fun isUsable(): Boolean {
        val bounds = hasValidBounds()
        val ok = !invalidated && surface?.isValid == true && bounds
        if (!ok) android.util.Log.i("SAQR_GESTURE", "strip usable=false invalidated=$invalidated surface=${surface != null} valid=${surface?.isValid} bounds=$bounds")
        return ok
    }

    suspend fun resize(next: LongBarLayout): Boolean {
        if (!isUsable()) return false
        if (next.region == region) {
            val texture = view.surfaceTexture ?: return false
            layout = next
            updateBufferSize(texture)
            return true
        }
        view.alpha = 0f
        layout = next
        val resized = CompletableDeferred<Boolean>()
        pendingResize = resized
        try {
            manager.updateViewLayout(view, longBarWindowParams(next.region, LongBarRegions.virtualDisplayName))
        } catch (_: RuntimeException) {
            return false
        }
        checkSurface()
        return withTimeoutOrNull(2_500L) { resized.await() } == true
    }

    fun showResized(visible: Boolean): Boolean {
        if (!isUsable()) return false
        pendingResize = null
        setVisible(visible)
        return true
    }

    fun setVisible(visible: Boolean) {
        view.alpha = if (visible && isUsable()) 1f else 0f
    }

    private fun checkSurface() {
        if (!attached) return
        if (!hasValidBounds()) {
            if (surface != null && pendingResize == null) invalidate()
            return
        }
        val texture = view.surfaceTexture ?: return
        pendingResize?.let {
            if (!it.isCompleted) {
                updateBufferSize(texture)
                it.complete(true)
            }
            return
        }
        if (ready.isCompleted) return
        updateBufferSize(texture)
        // Assign before completing: the waiter resumes inside complete() on Main.immediate and reads `surface`.
        val created = Surface(texture)
        surface = created
        ready.complete(created)
    }

    private fun updateBufferSize(texture: SurfaceTexture) {
        val size = layout.bufferSize
        // TextureView samples the buffer into its own bounds, so the overlay keeps the physical region.
        texture.setDefaultBufferSize(size.width, size.height)
    }

    private fun invalidate() {
        invalidated = true
        pendingResize?.complete(false)
        ready.complete(null)
        pendingResize?.complete(false)
        if (attached) {
            view.alpha = 0f
            onInvalidated()
        }
    }

    override fun close() {
        ready.complete(null)
        view.viewTreeObserver.removeOnGlobalLayoutListener(layoutListener)
        if (attached) {
            attached = false
            runCatching { manager.removeViewImmediate(view) }
        }
        surface?.release()
        surface = null
    }
}

internal fun Context.longBarDisplay(): Display =
    checkNotNull(getSystemService(DisplayManager::class.java).getDisplay(LongBarRegions.displayId))

internal fun Display.fitsLongBar(): Boolean =
    isValid && rotation == Surface.ROTATION_0 && LongBarRegions.supportsDisplay(mode.physicalWidth, mode.physicalHeight)

internal fun WindowManager.hasLongBarMetrics(): Boolean {
    val bounds = maximumWindowMetrics.bounds
    return bounds.left == 0 && bounds.top == 0 && LongBarRegions.supportsDisplay(bounds.width(), bounds.height())
}

@android.annotation.SuppressLint("RtlHardcoded")
internal fun longBarWindowParams(region: LongBarRegion, label: String) = WindowManager.LayoutParams(
    region.width, LongBarRegions.height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    // No FLAG_NOT_TOUCHABLE: Android caps non-touchable app overlays at 0.8 alpha (anti-tapjacking), which let the
    // instrument widgets show through the app. Display 2 has no touch input, so a touchable window takes no touches.
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
    PixelFormat.TRANSLUCENT,
).apply {
    // Physical coordinates remain fixed across locales.
    gravity = Gravity.TOP or Gravity.LEFT
    x = region.start
    y = 0
    setFitInsetsTypes(0)
    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    title = label
}
