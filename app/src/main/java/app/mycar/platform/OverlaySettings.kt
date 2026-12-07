package app.mycar.platform

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.view.ViewConfiguration
import androidx.core.content.edit
import app.mycar.core.ButtonVisibility
import app.mycar.core.ButtonVisibilityController
import app.mycar.ui.menu.ButtonFace
import app.mycar.ui.menu.IdleFade

enum class HotspotCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

class OverlaySettings(context: Context) : ButtonVisibilityController {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("saqr_overlay", Context.MODE_PRIVATE)

    /** Until the user chooses, the button shows over other apps whenever Saqr may draw there. */
    internal var enabled: Boolean
        get() = preferences.getBoolean(KEY_ENABLED, Settings.canDrawOverlays(appContext))
        set(value) = preferences.edit { putBoolean(KEY_ENABLED, value) }

    override val visibility: ButtonVisibility
        get() = ButtonVisibility.entries.firstOrNull { it.name == preferences.getString(KEY_VISIBILITY, null) }
            ?: ButtonVisibility.SHOWN

    var hotspotCorner: HotspotCorner
        get() = HotspotCorner.entries.firstOrNull { it.name == preferences.getString(KEY_CORNER, null) }
            ?: HotspotCorner.TOP_LEFT
        set(value) = preferences.edit { putString(KEY_CORNER, value.name) }

    /** Centre of the floating button from the top of the screen, in design units. Null until the user drags it. */
    var buttonCenterY: Float?
        get() = preferences.getFloat(KEY_BUTTON_Y, -1f).takeIf { it >= 0f }
        set(value) = preferences.edit { if (value == null) remove(KEY_BUTTON_Y) else putFloat(KEY_BUTTON_Y, value) }

    /** Seconds without a touch before the collapsed button goes faint. */
    var idleFadeSeconds: Int
        get() = IdleFade.seconds(preferences.getInt(KEY_FADE_SECONDS, IdleFade.DEFAULT_SECONDS))
        set(value) = preferences.edit { putInt(KEY_FADE_SECONDS, IdleFade.seconds(value)) }

    /** How solid the faint button is, in percent. At 100 it does not fade at all. */
    var idleOpacity: Int
        get() = IdleFade.opacity(preferences.getInt(KEY_IDLE_OPACITY, IdleFade.DEFAULT_OPACITY))
        set(value) = preferences.edit { putInt(KEY_IDLE_OPACITY, IdleFade.opacity(value)) }

    /** Which picture the button wears. The Saqr mark until the user picks a photo. */
    var buttonFace: ButtonFace
        get() = ButtonFace.entries.firstOrNull { it.name == preferences.getString(KEY_FACE, null) } ?: ButtonFace.SAQR
        set(value) = preferences.edit { putString(KEY_FACE, value.name) }

    /** Changes whenever the user's own button image changes. Zero means the Saqr mark. */
    var buttonImageStamp: Long
        get() = preferences.getLong(KEY_IMAGE, 0L)
        set(value) = preferences.edit { putLong(KEY_IMAGE, value) }

    var doubleTapTimeoutMs: Long
        get() = preferences.getLong(KEY_TIMEOUT, ViewConfiguration.getDoubleTapTimeout().toLong())
        set(value) {
            require(value > 0) { "Double-tap timeout must be positive" }
            preferences.edit { putLong(KEY_TIMEOUT, value) }
        }

    override fun setVisibility(visibility: ButtonVisibility) {
        preferences.edit { putString(KEY_VISIBILITY, visibility.name) }
    }

    override fun observeVisibility(observer: (ButtonVisibility) -> Unit): AutoCloseable =
        observe(setOf(KEY_VISIBILITY)) { observer(visibility) }

    internal fun observeWindowSettings(observer: () -> Unit): AutoCloseable =
        observe(setOf(KEY_VISIBILITY, KEY_CORNER, KEY_TIMEOUT, KEY_IMAGE, KEY_FACE, KEY_FADE_SECONDS, KEY_IDLE_OPACITY), observer)

    private fun observe(keys: Set<String>, observer: () -> Unit): AutoCloseable {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in keys) observer()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        val subscription = AutoCloseable { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
        try {
            observer()
        } catch (exception: Exception) {
            subscription.close()
            throw exception
        }
        return subscription
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_VISIBILITY = "button_visibility"
        const val KEY_CORNER = "corner"
        const val KEY_TIMEOUT = "double_tap_timeout_ms"
        const val KEY_BUTTON_Y = "button_center_y"
        const val KEY_IMAGE = "button_image_stamp"
        const val KEY_FACE = "button_face"
        const val KEY_FADE_SECONDS = "idle_fade_seconds"
        const val KEY_IDLE_OPACITY = "idle_opacity"
    }
}
