package app.mycar.platform

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.mycar.R
import app.mycar.core.ButtonVisibility
import app.mycar.ui.menu.ButtonFace
import app.mycar.ui.menu.MenuSide
import app.mycar.ui.menu.OverlayGeometry
import app.mycar.ui.menu.WindowBox
import kotlin.math.abs

/** What the launcher drawn in the overlay windows can read and ask of them. */
internal interface OverlayWindowScope {
    val context: Context

    /** True while the button is faint from sitting idle. */
    val faded: Boolean

    /** Design units to pixels, the same 2560-wide canvas as the app. */
    val scale: Float

    /** Centre of the button from the top of the screen, in design units. Follows the drag. */
    val centerY: Float

    /** Which picture the button wears, and the user's own photo when there is one. */
    val face: ButtonFace
    val image: ImageBitmap?

    /** True while one of Saqr's own screens is in front on the main display. */
    val saqrInFront: Boolean

    /** When a finger last came down on the button, on the uptime clock, and the idle look to apply after a wait. */
    val lastTouchMs: Long
    val idleFadeMs: Long
    val idleAlpha: Float

    /** True while the cluster is open around the button. */
    val open: Boolean
    fun showCluster(open: Boolean)

    /** Keeps the cluster's window taking touches for a sheet shown in it after the cluster has closed. */
    fun holdPanel(hold: Boolean)

    /** Which edge the button sits by. */
    fun setSide(side: MenuSide)
    fun wake()
    fun hide()
}

/**
 * The floating launcher's two windows, both added once and never resized, because a window resized on
 * every open shows a blank frame. The button's window is exactly as big as the button, so the car's
 * own screen stays touchable around it; dragging moves it up and down. The cluster's window covers the
 * screen and rests see-through and untouchable until the cluster opens. Neither takes key focus.
 */
internal class OverlayButtonWindow(
    override val context: Context,
    private val settings: OverlaySettings,
    button: @Composable (OverlayWindowScope) -> Unit,
    panel: @Composable (OverlayWindowScope) -> Unit,
) : AutoCloseable, OverlayWindowScope {
    private val windows = checkNotNull(context.getSystemService(WindowManager::class.java))
    private val owner = WindowOwner()
    private val screen = windows.maximumWindowMetrics.bounds
    private var side = MenuSide.LEFT
    private var hold = false
    private var panelActive = false
    private val rest = Runnable { applyPanel(false) }

    /** SHOWN, FADED or HIDDEN. Hidden, the button's window stays where it is, see-through and untouchable. */
    var visibility by mutableStateOf(settings.visibility)
        private set
    override val faded: Boolean get() = visibility == ButtonVisibility.FADED
    override val scale: Float = OverlayGeometry.scale(screen.width())
    override var centerY by mutableFloatStateOf(
        OverlayGeometry.clampCenterY(settings.buttonCenterY ?: (screen.height() / scale * OverlayGeometry.DEFAULT_Y_FRACTION), screen.height() / scale),
    )
        private set
    override var saqrInFront by mutableStateOf(false)
    override var open by mutableStateOf(false)
        private set
    override var lastTouchMs by mutableLongStateOf(SystemClock.uptimeMillis())
        private set
    override var idleFadeMs by mutableLongStateOf(settings.idleFadeSeconds * 1000L)
        private set
    override var idleAlpha by mutableFloatStateOf(settings.idleOpacity / 100f)
        private set
    private var imageStamp = settings.buttonImageStamp
    override var face by mutableStateOf(settings.buttonFace)
        private set
    override var image by mutableStateOf(if (imageStamp != 0L) ButtonImage.load(context) else null)
        private set

    private fun compose(content: @Composable (OverlayWindowScope) -> Unit) = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent { content(this@OverlayButtonWindow) }
    }

    private fun host(view: FrameLayout, content: ComposeView) = view.apply {
        setBackgroundColor(Color.TRANSPARENT)
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        addView(content)
    }

    private val panelView = host(FrameLayout(context), compose(panel))
    private val buttonView = host(DragLayer(context), compose(button).apply { id = R.id.overlay_button_host })

    init {
        try {
            // The cluster's window goes in first, so the button's window sits above it and keeps taking taps.
            windows.addView(panelView, panelParams(false))
            windows.addView(buttonView, buttonParams())
        } catch (exception: RuntimeException) {
            close()
            throw exception
        }
    }

    private fun params(box: WindowBox, touchable: Boolean, alpha: Float) = WindowManager.LayoutParams(
        box.width, box.height, box.x, box.y,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        // Positions are whole-screen pixels in both windows, so the cluster opens exactly around the button.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        this.alpha = alpha
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    private fun panelParams(active: Boolean): WindowManager.LayoutParams {
        val spec = OverlayGeometry.panel(active, screen.width(), screen.height())
        return params(spec.box, spec.touchable, spec.alpha)
    }

    private fun buttonParams(): WindowManager.LayoutParams {
        val shown = visibility != ButtonVisibility.HIDDEN
        return params(OverlayGeometry.collapsed(side, screen.width(), screen.height(), centerY), touchable = shown, alpha = if (shown) 1f else 0f)
    }

    private fun update(view: View, params: WindowManager.LayoutParams) {
        try {
            windows.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
            // The window is already gone, for example on a disconnected display.
        }
    }

    private fun applyPanel(active: Boolean) {
        if (panelActive == active) return
        panelActive = active
        update(panelView, panelParams(active))
    }

    private fun syncPanel() {
        panelView.removeCallbacks(rest)
        // Awake at once; back to rest only after the closing animation has played.
        if (open || hold) applyPanel(true) else panelView.postDelayed(rest, REST_DELAY_MS)
    }

    override fun showCluster(open: Boolean) {
        if (this.open == open) return
        this.open = open
        syncPanel()
    }

    override fun holdPanel(hold: Boolean) {
        if (this.hold == hold) return
        this.hold = hold
        syncPanel()
    }

    override fun setSide(side: MenuSide) {
        if (this.side == side) return
        this.side = side
        update(buttonView, buttonParams())
    }

    override fun wake() = settings.setVisibility(ButtonVisibility.SHOWN)
    override fun hide() = settings.setVisibility(ButtonVisibility.HIDDEN)

    /** Picks up changed overlay settings: shown, faded or hidden, and the button picture. */
    fun refresh() {
        val now = settings.visibility
        if (now != visibility) {
            visibility = now
            if (now == ButtonVisibility.HIDDEN) showCluster(false)
            update(buttonView, buttonParams())
        }
        face = settings.buttonFace
        idleFadeMs = settings.idleFadeSeconds * 1000L
        idleAlpha = settings.idleOpacity / 100f
        val stamp = settings.buttonImageStamp
        if (stamp == imageStamp) return
        imageStamp = stamp
        image = if (stamp != 0L) ButtonImage.load(context) else null
    }

    override fun close() {
        panelView.removeCallbacks(rest)
        windows.removeOverlayView(buttonView)
        windows.removeOverlayView(panelView)
        owner.destroy()
    }

    /** Turns a vertical drag on the button into a move of its window. Taps pass through to the button. */
    private inner class DragLayer(context: Context) : FrameLayout(context) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downY = 0f
        private var startCenterY = 0f
        private var dragging = false

        override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
            // Seen here before the button handles it, so a faint button is solid again before the tap lands.
            if (event.actionMasked == MotionEvent.ACTION_DOWN) lastTouchMs = SystemClock.uptimeMillis()
            if (open) return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // Screen coordinates: the window moves under the finger, so its own coordinates would lie.
                    downY = event.rawY
                    startCenterY = centerY
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> if (abs(event.rawY - downY) > slop) dragging = true
            }
            return dragging
        }

        @SuppressLint("ClickableViewAccessibility") // A drag only: the tap target is the Compose button below.
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (!dragging) return super.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    centerY = OverlayGeometry.dragged(startCenterY, event.rawY - downY, screen.width(), screen.height())
                    update(this, buttonParams())
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    settings.buttonCenterY = centerY
                }
            }
            return true
        }
    }

    private class WindowOwner : SavedStateRegistryOwner {
        override val lifecycle = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)
        override val savedStateRegistry = controller.savedStateRegistry

        init {
            controller.performAttach()
            controller.performRestore(null)
            lifecycle.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            lifecycle.currentState = Lifecycle.State.DESTROYED
        }
    }

    private companion object {
        const val REST_DELAY_MS = 350L
    }
}
