package app.mycar.platform

import android.content.Context
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import app.mycar.core.DoubleTapDetector

internal class CornerHotspot(context: Context, val corner: HotspotCorner, val timeoutMs: Long, onRestore: () -> Unit) :
    AutoCloseable {
    private val windows = checkNotNull(context.getSystemService(WindowManager::class.java))
    private val taps = DoubleTapDetector(timeoutMs)
    private val view = View(context).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        setOnClickListener {
            if (taps.tap(SystemClock.uptimeMillis())) onRestore()
        }
    }

    init {
        windows.addView(view, WindowManager.LayoutParams(
            SIZE_PX,
            SIZE_PX,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            val cornerGravity = when (corner) {
                HotspotCorner.TOP_LEFT -> Gravity.TOP or Gravity.START
                HotspotCorner.TOP_RIGHT -> Gravity.TOP or Gravity.END
                HotspotCorner.BOTTOM_LEFT -> Gravity.BOTTOM or Gravity.START
                HotspotCorner.BOTTOM_RIGHT -> Gravity.BOTTOM or Gravity.END
            }
            // Corner names refer to the physical screen even when the app uses RTL text.
            gravity = Gravity.getAbsoluteGravity(cornerGravity, View.LAYOUT_DIRECTION_LTR)
        })
    }

    override fun close() = windows.removeOverlayView(view)

    private companion object {
        const val SIZE_PX = 48
    }
}
