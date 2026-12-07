package app.mycar.platform

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Display
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.annotation.MainThread
import app.mycar.core.LongBarRegion

@MainThread
internal class LongBarPreview(private val context: Context) {
    private var window: PreviewWindow? = null

    fun show(region: LongBarRegion?) {
        if (region == null || !Settings.canDrawOverlays(context)) {
            close()
            return
        }
        try {
            val current = window ?: PreviewWindow(context.longBarDisplay()).also { window = it }
            current.show(region)
        } catch (_: RuntimeException) {
            close()
        }
    }

    private fun close() {
        window?.close()
        window = null
    }

    private inner class PreviewWindow(private val display: Display) : AutoCloseable {
        private val overlay = context.createDisplayContext(display)
            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        private val manager = overlay.getSystemService(WindowManager::class.java)
        private val view = View(overlay).apply {
            alpha = 0f
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(6, Color.argb(184, 255, 195, 64))
            }
        }
        private var region: LongBarRegion? = null
        private val location = IntArray(2)
        private val layout = ViewTreeObserver.OnGlobalLayoutListener(::publish)
        private var attached = false

        fun show(next: LongBarRegion) {
            if (region == next) return
            check(display.fitsLongBar() && manager.hasLongBarMetrics())
            region = next
            view.alpha = 0f
            val params = longBarWindowParams(next, "Saqr long bar preview")
            if (attached) {
                manager.updateViewLayout(view, params)
            } else {
                view.viewTreeObserver.addOnGlobalLayoutListener(layout)
                manager.addView(view, params)
                attached = true
            }
            publish()
        }

        private fun publish() {
            view.getLocationOnScreen(location)
            val fits = region?.matchesWindow(location[0], location[1], view.width, view.height) == true
            view.alpha = if (attached && fits && display.fitsLongBar() && manager.hasLongBarMetrics()) 1f else 0f
        }

        override fun close() {
            view.viewTreeObserver.removeOnGlobalLayoutListener(layout)
            if (attached) runCatching { manager.removeViewImmediate(view) }
            attached = false
        }
    }
}
