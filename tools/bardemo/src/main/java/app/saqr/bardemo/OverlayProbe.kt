package app.saqr.bardemo

import android.app.Activity
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.TextureView
import android.view.WindowManager

// ponytail: throwaway repro of Saqr's MiddleStripWindow on display 2; logs every step under SAQR_PROBE.
class OverlayProbe : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val t = "SAQR_PROBE"
        try {
            val display = getSystemService(DisplayManager::class.java).getDisplay(2)
            Log.i(t, "display2=$display mode=${display?.mode} rot=${display?.rotation}")
            val ctx: Context = createDisplayContext(display!!).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            val wm = ctx.getSystemService(WindowManager::class.java)
            Log.i(t, "metrics=${wm.maximumWindowMetrics.bounds}")
            val view = TextureView(ctx).apply { isOpaque = false }
            val p = WindowManager.LayoutParams(1170, 284, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT).apply {
                gravity = Gravity.TOP or Gravity.LEFT; x = 2280; y = 0; setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                title = "SaqrProbeStrip"
            }
            wm.addView(view, p)
            Log.i(t, "addView ok")
            view.postDelayed({
                val loc = IntArray(2); view.getLocationOnScreen(loc)
                Log.i(t, "attached=${view.isAttachedToWindow} loc=${loc[0]},${loc[1]} size=${view.width}x${view.height} texture=${view.surfaceTexture != null}")
            }, 1500)
        } catch (e: Throwable) {
            Log.w(t, "FAILED", e)
        }
    }
}
