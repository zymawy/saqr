package app.mycar.platform

import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import app.mycar.R
import app.mycar.core.AppComponent
import app.mycar.core.DisplayRegistry
import app.mycar.core.LongBarRegions
import app.mycar.core.SceneOutcome
import app.mycar.core.ScenePort
import app.mycar.core.ScreenId
import app.mycar.core.ScreenSpec

class AndroidDisplayPort(
    private val activity: ComponentActivity,
    private val registry: DisplayRegistry = DisplayRegistry(),
    onMirrorConsentResult: (SceneOutcome) -> Unit = {},
) : ScenePort {
    private val displays = checkNotNull(activity.getSystemService(DisplayManager::class.java))
    private val mirrorController = MirrorController(activity, displays, onMirrorConsentResult)

    fun screens(): List<ScreenSpec> = registry.resolveAll(
        displays.displays.filterNot {
            it.displayId == UNWIRED_DISPLAY_ID || it.name == LongBarRegions.virtualDisplayName
        }.map { ScreenId(it.displayId) },
    )

    @MainThread
    fun observeScreens(onChange: (List<ScreenSpec>) -> Unit): AutoCloseable {
        var observing = true
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = publish()
            override fun onDisplayRemoved(displayId: Int) = publish()
            override fun onDisplayChanged(displayId: Int) = publish()

            private fun publish() {
                if (observing) onChange(screens())
            }
        }
        displays.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        val subscription = AutoCloseable {
            observing = false
            displays.unregisterDisplayListener(listener)
        }
        try {
            onChange(screens())
        } catch (exception: Exception) {
            subscription.close()
            throw exception
        }
        return subscription
    }

    override fun launch(app: AppComponent, screen: ScreenId): SceneOutcome = launch(activity, app, screen)

    /** Requests the system dialog. The result is delivered separately from this request. */
    @MainThread
    fun requestMirrorConsent(to: ScreenId): SceneOutcome = mirrorController.requestConsent(to)

    @MainThread
    override fun mirror(from: ScreenId, to: ScreenId, on: Boolean): SceneOutcome {
        if (from.value != Display.DEFAULT_DISPLAY) return SceneOutcome.Failure("Only the main display can be captured")
        return mirrorController.setMirroring(to, on)
    }

    val audioUnavailableReason: String get() = activity.getString(R.string.audio_zones_unavailable)

    override fun setAudio(screen: ScreenId, zone: Int): SceneOutcome = SceneOutcome.Failure(audioUnavailableReason)

    companion object {
        // Android reports display 3 on the G700 trim even though no physical panel is connected.
        private const val UNWIRED_DISPLAY_ID = 3

        internal fun launch(context: Context, app: AppComponent, screen: ScreenId): SceneOutcome {
            if (screen.value == LongBarRegions.displayId) return SceneOutcome.Failure(STRIP_WINDOW_UNAVAILABLE)
            val displays = context.getSystemService(DisplayManager::class.java)
            if (screen.value == UNWIRED_DISPLAY_ID || displays?.getDisplay(screen.value) == null) {
                return SceneOutcome.Failure("Display ${screen.value} is unavailable")
            }
            if (screen.value != Display.DEFAULT_DISPLAY &&
                !context.packageManager.hasSystemFeature(PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)
            ) {
                return SceneOutcome.Failure("This device cannot launch activities on other displays")
            }
            val component = if (app.activityClassName.startsWith('.')) {
                ComponentName.createRelative(app.packageName, app.activityClassName)
            } else {
                ComponentName(app.packageName, app.activityClassName)
            }
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                val activities = checkNotNull(context.getSystemService(ActivityManager::class.java))
                if (!activities.isActivityStartAllowedOnDisplay(context, screen.value, intent)) {
                    SceneOutcome.Failure("Activity launch is restricted on display ${screen.value}")
                } else {
                    val options = ActivityOptions.makeBasic().setLaunchDisplayId(screen.value)
                    context.startActivity(intent, options.toBundle())
                    SceneOutcome.Success
                }
            } catch (exception: RuntimeException) {
                SceneOutcome.Failure(exception.message ?: "Could not launch the app")
            }
        }
    }
}
