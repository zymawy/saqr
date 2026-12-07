package app.mycar.platform

import android.app.Activity
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.annotation.MainThread
import app.mycar.R
import app.mycar.core.LongBarRegions
import app.mycar.core.SceneOutcome
import app.mycar.core.ScreenId

class MirrorService : Service(), DisplayManager.DisplayListener {
    private val displays by lazy { checkNotNull(getSystemService(DisplayManager::class.java)) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val binder = LocalBinder()

    private var projection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var target: TargetWindow? = null
    private var foreground = false

    override fun onCreate() {
        super.onCreate()
        displays.registerDisplayListener(this, mainHandler)
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            endSession()
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) {
            if (projection == null) stopSelf(startId)
            return START_NOT_STICKY
        }

        val id = intent.getIntExtra(EXTRA_TARGET, Display.INVALID_DISPLAY)
        val consent = intent.getParcelableExtra(EXTRA_CONSENT, Intent::class.java)
        if (id < 0 || id == LongBarRegions.displayId || consent == null || !Settings.canDrawOverlays(this)) {
            if (projection == null) stopSelf(startId)
            return START_NOT_STICKY
        }

        try {
            if (projection == null) {
                startForeground(
                    NOTIFICATION_ID,
                    foregroundNotification(
                        NOTIFICATION_ID, CHANNEL, R.string.mirror_notification,
                        android.R.drawable.ic_menu_camera, R.string.mirror_stop,
                        Intent(this, MirrorService::class.java).setAction(ACTION_STOP),
                    ),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
                )
                foreground = true
                val manager = checkNotNull(getSystemService(MediaProjectionManager::class.java))
                val session = checkNotNull(manager.getMediaProjection(Activity.RESULT_OK, consent))
                val callback = object : MediaProjection.Callback() {
                    override fun onStop() {
                        if (projection === session) endSession()
                    }
                }
                projection = session
                projectionCallback = callback
                session.registerCallback(callback, mainHandler)
            }
            val result = setMirroring(ScreenId(id), true)
            if (result is SceneOutcome.Failure && projection != null && target == null) endSession()
        } catch (exception: RuntimeException) {
            Log.w(TAG, "Could not start screen sharing", exception)
            endSession()
        }
        return START_NOT_STICKY
    }

    override fun onDisplayAdded(displayId: Int) = Unit
    override fun onDisplayChanged(displayId: Int) = Unit

    override fun onDisplayRemoved(displayId: Int) {
        if (target?.id?.value == displayId) endSession()
    }

    override fun onDestroy() {
        displays.unregisterDisplayListener(this)
        closeSession()
        super.onDestroy()
    }

    inner class LocalBinder : Binder() {
        @MainThread
        fun isSharing(): Boolean = projection != null

        @MainThread
        fun setMirroring(to: ScreenId, on: Boolean): SceneOutcome = this@MirrorService.setMirroring(to, on)
    }

    private fun setMirroring(to: ScreenId, on: Boolean): SceneOutcome {
        if (to.value == LongBarRegions.displayId) return SceneOutcome.Failure(STRIP_MIRROR_UNAVAILABLE)
        if (!on) {
            if (target?.id == to) endSession()
            return SceneOutcome.Success
        }
        if (projection == null) return SceneOutcome.Failure("Start screen sharing and grant consent first")
        if (to.value == Display.DEFAULT_DISPLAY) return SceneOutcome.Failure("Choose a display other than the main screen")
        if (!Settings.canDrawOverlays(this)) return SceneOutcome.Failure("Allow Saqr to draw over other apps first")
        val display = displays.getDisplay(to.value) ?: return SceneOutcome.Failure("Display ${to.value} is unavailable")
        if (target?.id == to) return SceneOutcome.Success

        return try {
            val window = TargetWindow(to, overlayContext(display))
            detachTarget()
            target = window
            window.attach()
            SceneOutcome.Success
        } catch (exception: RuntimeException) {
            Log.w(TAG, "Could not attach the mirror window", exception)
            endSession()
            SceneOutcome.Failure(exception.message ?: "Could not open the mirror window")
        }
    }

    private fun updateSurface(holder: SurfaceHolder, width: Int, height: Int, densityDpi: Int) {
        val session = projection ?: return
        if (width <= 0 || height <= 0 || !holder.surface.isValid) return

        try {
            val existing = virtualDisplay
            if (existing == null) {
                virtualDisplay = checkNotNull(session.createVirtualDisplay(
                    "SaqrMirror", width, height, densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    holder.surface, null, null,
                ))
            } else {
                existing.resize(width, height, densityDpi)
                existing.surface = holder.surface
            }
        } catch (exception: RuntimeException) {
            Log.w(TAG, "Could not render the mirror surface", exception)
            endSession()
        }
    }

    private fun detachTarget() {
        val window = target ?: return
        target = null
        try {
            virtualDisplay?.surface = null
        } finally {
            window.close()
        }
    }

    private fun endSession() {
        closeSession()
        stopSelf()
    }

    private fun closeSession() {
        val session = projection
        val callback = projectionCallback
        val display = virtualDisplay
        val window = target
        projection = null
        projectionCallback = null
        virtualDisplay = null
        target = null

        releaseResource("virtual display") { display?.release() }
        releaseResource("mirror window") { window?.close() }
        if (callback != null) releaseResource("projection callback") { session?.unregisterCallback(callback) }
        releaseResource("projection") { session?.stop() }
        if (foreground) {
            foreground = false
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    private inline fun releaseResource(name: String, release: () -> Unit) {
        try {
            release()
        } catch (exception: RuntimeException) {
            Log.w(TAG, "Could not release $name", exception)
        }
    }

    private inner class TargetWindow(val id: ScreenId, context: Context) : SurfaceHolder.Callback {
        private val manager = checkNotNull(context.getSystemService(WindowManager::class.java))
        private val view = SurfaceView(context).apply { holder.addCallback(this@TargetWindow) }
        private var attached = false

        fun attach() {
            manager.addView(view, WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE,
            ))
            attached = true
        }

        fun close() {
            view.holder.removeCallback(this)
            if (attached) manager.removeOverlayView(view)
            attached = false
        }

        override fun surfaceCreated(holder: SurfaceHolder) = Unit

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            if (target === this) updateSurface(holder, width, height, view.resources.displayMetrics.densityDpi)
        }

        override fun surfaceDestroyed(holder: SurfaceHolder) {
            if (target !== this) return
            try {
                virtualDisplay?.surface = null
            } catch (exception: RuntimeException) {
                Log.w(TAG, "Could not detach the mirror surface", exception)
                endSession()
            }
        }
    }

    companion object {
        private const val TAG = "SaqrMirror"
        private const val CHANNEL = "screen_sharing"
        private const val NOTIFICATION_ID = 1101
        private const val ACTION_START = "app.mycar.mirror.START"
        private const val ACTION_STOP = "app.mycar.mirror.STOP"
        private const val EXTRA_TARGET = "target"
        private const val EXTRA_CONSENT = "consent"

        internal fun start(context: Context, to: ScreenId, consent: Intent): SceneOutcome = try {
            val intent = Intent(context, MirrorService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_TARGET, to.value).putExtra(EXTRA_CONSENT, consent)
            context.startForegroundService(intent)
            SceneOutcome.Success
        } catch (exception: RuntimeException) {
            SceneOutcome.Failure(exception.message ?: "Could not start screen sharing")
        }
    }
}
