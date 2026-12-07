package app.mycar.platform

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.hardware.display.DisplayManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import app.mycar.core.LongBarRegions
import app.mycar.core.SceneOutcome
import app.mycar.core.ScreenId

internal class MirrorController(
    private val activity: ComponentActivity,
    private val displays: DisplayManager,
    private val onConsentResult: (SceneOutcome) -> Unit,
) : DefaultLifecycleObserver, ServiceConnection {
    private var binder: MirrorService.LocalBinder? = null
    private var bound = false
    private var pendingTarget = activity.savedStateRegistry.consumeRestoredStateForKey(STATE_KEY)
        ?.getInt(TARGET_KEY, Display.INVALID_DISPLAY)?.takeIf { it >= 0 }?.let(::ScreenId)

    private val consentLauncher = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val target = pendingTarget
        pendingTarget = null
        if (target != null) {
            val consent = result.data
            val outcome = if (result.resultCode == Activity.RESULT_OK && consent != null) {
                MirrorService.start(activity, target, consent)
            } else {
                SceneOutcome.Failure("Screen sharing permission was declined")
            }
            onConsentResult(outcome)
        }
    }

    init {
        activity.savedStateRegistry.registerSavedStateProvider(STATE_KEY) {
            Bundle().apply { pendingTarget?.let { putInt(TARGET_KEY, it.value) } }
        }
        activity.lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        bound = activity.bindService(Intent(activity, MirrorService::class.java), this, Context.BIND_AUTO_CREATE)
    }

    override fun onStop(owner: LifecycleOwner) {
        if (bound) activity.unbindService(this)
        bound = false
        binder = null
    }

    override fun onServiceConnected(name: ComponentName, service: IBinder) {
        binder = service as? MirrorService.LocalBinder
    }

    override fun onServiceDisconnected(name: ComponentName) {
        binder = null
    }

    fun requestConsent(to: ScreenId): SceneOutcome {
        if (to.value == LongBarRegions.displayId) return SceneOutcome.Failure(STRIP_MIRROR_UNAVAILABLE)
        if (pendingTarget != null) return SceneOutcome.Failure("A screen sharing request is already open")
        if (to.value == Display.DEFAULT_DISPLAY) return SceneOutcome.Failure("Choose a display other than the main screen")
        if (displays.getDisplay(to.value) == null) return SceneOutcome.Failure("Display ${to.value} is unavailable")
        if (!Settings.canDrawOverlays(activity)) return SceneOutcome.Failure("Allow Saqr to draw over other apps first")
        val service = binder
        if (service != null && service.isSharing()) return service.setMirroring(to, true)

        return try {
            val manager = checkNotNull(activity.getSystemService(MediaProjectionManager::class.java))
            pendingTarget = to
            consentLauncher.launch(manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()))
            SceneOutcome.Success
        } catch (exception: RuntimeException) {
            pendingTarget = null
            SceneOutcome.Failure(exception.message ?: "Could not open screen sharing permission")
        }
    }

    fun setMirroring(to: ScreenId, on: Boolean): SceneOutcome = binder?.setMirroring(to, on)
        ?: SceneOutcome.Failure("The screen sharing service is not connected")

    private companion object {
        const val STATE_KEY = "app.mycar.mirror.consent"
        const val TARGET_KEY = "target"
    }
}
