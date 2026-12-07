package app.mycar.wiring

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.core.content.edit
import app.mycar.cardata.FuelGrade
import app.mycar.core.AppComponent
import app.mycar.core.LongBarRegions
import app.mycar.core.LongBarZoom
import app.mycar.core.PinnedApps
import app.mycar.core.Scene
import app.mycar.core.SceneStep
import app.mycar.core.ScreenId
import app.mycar.core.WheelAction
import app.mycar.core.WheelKeys
import app.mycar.ui.components.McIcon
import app.mycar.ui.data.ButtonPrefs
import app.mycar.ui.data.KIDS_SCENE_ID
import app.mycar.ui.data.KIDS_SCENE_NAME
import app.mycar.ui.data.SceneCard
import app.mycar.ui.data.Settings
import app.mycar.ui.data.SettingsStore
import app.mycar.ui.data.ShowMethod
import app.mycar.ui.data.SystemToggle
import app.mycar.ui.format.DistUnit
import app.mycar.ui.format.PressUnit
import app.mycar.ui.format.TempUnit
import app.mycar.ui.format.Units
import app.mycar.ui.i18n.L10n
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.math.BigDecimal

/* Settings, button preferences and scenes kept in SharedPreferences. Unreadable values fall back to defaults. */

internal fun uiPrefs(context: Context): SharedPreferences = context.applicationContext.getSharedPreferences("saqr_ui", Context.MODE_PRIVATE)

private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E): E =
    enumValues<E>().firstOrNull { it.name == getString(key, null) } ?: default

private inline fun <reified E : Enum<E>> SharedPreferences.enumSet(key: String, default: Set<E>): Set<E> =
    getStringSet(key, null)?.mapNotNull { name -> enumValues<E>().firstOrNull { it.name == name } }?.toSet() ?: default

private fun SharedPreferences.price(key: String, default: BigDecimal): BigDecimal =
    getString(key, null)?.toBigDecimalOrNull()?.takeIf { it.signum() >= 0 } ?: default

private const val FIELD = "\u001f"
private const val ITEM = "\u001e"
private const val LONG_BAR_ALIGNMENT = "long_bar_alignment"
private const val LONG_BAR_WIDTH = "long_bar_width"
private const val LONG_BAR_ZOOM = "long_bar_zoom"

private fun component(text: String): AppComponent? {
    val parts = text.split('/')
    return if (parts.size == 2 && parts.all(String::isNotBlank)) AppComponent(parts[0], parts[1]) else null
}

private fun AppComponent.text() = "$packageName/$activityClassName"

internal fun loadSettings(p: SharedPreferences, defaultPins: List<AppComponent>): Settings {
    val d = Settings()
    val prices = d.prices.mapValues { (grade, price) -> p.price("price_${grade.name}", price) }
    return Settings(
        nickname = L10n(p.getString("nick_en", null) ?: d.nickname.en, p.getString("nick_ar", null) ?: d.nickname.ar),
        appName = L10n(p.getString("app_en", null) ?: d.appName.en, p.getString("app_ar", null) ?: d.appName.ar),
        wallpaper = p.enum("wallpaper", d.wallpaper),
        photoUri = p.getString("photo", null),
        accent = p.getLong("accent", d.accent),
        dark = p.getBoolean("dark", d.dark),
        lang = p.enum("lang", d.lang),
        menuSide = p.enum("menu_side", d.menuSide),
        menuStyle = p.enum("menu_style", d.menuStyle),
        iconSize = p.enum("icon_size", d.iconSize),
        pins = PinnedApps(p.getString("pins", null)?.split(ITEM)?.mapNotNull(::component) ?: defaultPins),
        units = Units(p.enum("dist", DistUnit.KM), p.enum("temp", TempUnit.C), p.enum("press", PressUnit.BAR)),
        prices = prices,
        grade = p.enum("grade", d.grade),
        toggles = p.enumSet("toggles", emptySet<SystemToggle>()),
        dimBehindMenu = p.getBoolean("dim_behind_menu", false),
        longBar = LongBarRegions.clamp(p.enum(LONG_BAR_ALIGNMENT, d.longBar.alignment), p.getInt(LONG_BAR_WIDTH, d.longBar.width)),
        longBarZoom = LongBarZoom.fromPercent(p.getInt(LONG_BAR_ZOOM, d.longBarZoom.percent)) ?: d.longBarZoom,
        wheelActions = WheelKeys.codes.associateWith { p.enum("wheel_action_$it", WheelAction.NONE) }
            .filterValues { it != WheelAction.NONE },
    )
}

private fun saveSettings(p: SharedPreferences, s: Settings) = p.edit {
    putString("nick_en", s.nickname.en).putString("nick_ar", s.nickname.ar)
    putString("app_en", s.appName.en).putString("app_ar", s.appName.ar)
    putString("wallpaper", s.wallpaper.name).putString("photo", s.photoUri)
    putLong("accent", s.accent).putBoolean("dark", s.dark).putString("lang", s.lang.name)
    putString("menu_side", s.menuSide.name).putString("menu_style", s.menuStyle.name).putString("icon_size", s.iconSize.name)
    putString("pins", s.pins.ordered.joinToString(ITEM) { it.text() })
    putString("dist", s.units.dist.name).putString("temp", s.units.temp.name).putString("press", s.units.press.name)
    FuelGrade.entries.forEach { grade -> putString("price_${grade.name}", s.prices[grade]?.toPlainString()) }
    putString("grade", s.grade.name)
    putStringSet("toggles", s.toggles.map { it.name }.toSet())
    putBoolean("dim_behind_menu", s.dimBehindMenu)
    putString(LONG_BAR_ALIGNMENT, s.longBar.alignment.name).putInt(LONG_BAR_WIDTH, s.longBar.width)
    putInt(LONG_BAR_ZOOM, s.longBarZoom.percent)
    WheelKeys.codes.forEach { code ->
        val action = s.wheelActions[code]
        putString("wheel_action_$code", action?.takeUnless { it == WheelAction.NONE }?.name)
    }
}

class PrefsSettingsStore(context: Context, defaultPins: List<AppComponent> = emptyList()) : SettingsStore {
    private val prefs = uiPrefs(context)
    override val settings = MutableStateFlow(loadSettings(prefs, defaultPins))

    init {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            val default = LongBarRegions.default
            val saved = if (prefs.contains(LONG_BAR_WIDTH)) prefs.getInt(LONG_BAR_WIDTH, default.width).toString() else "unset"
            val region = settings.value.longBar
            Log.d("SaqrStripTouch", "Strip preferences: defaultWidth=${default.width} savedWidth=$saved " +
                "appliedWidth=${region.width} alignment=${region.alignment} range=${region.start}..${region.end}")
        }
    }

    override fun update(transform: (Settings) -> Settings) {
        settings.update(transform)
        saveSettings(prefs, settings.value)
    }
}

/** The part of [ButtonPrefs] the overlay does not own: show methods, idle fade, auto-hide. */
internal fun loadButtonPrefs(p: SharedPreferences): ButtonPrefs {
    val d = ButtonPrefs()
    return d.copy(
        showWith = p.enumSet("show_with", d.showWith) + ShowMethod.NOTIFICATION,
        hideOnFullscreenVideo = p.getBoolean("hide_video", false),
        hideAboveKmh = p.getInt("hide_kmh", 0).takeIf { it > 0 },
    )
}

internal fun saveButtonPrefs(p: SharedPreferences, b: ButtonPrefs) = p.edit {
    putStringSet("show_with", b.showWith.map { it.name }.toSet())
    putBoolean("hide_video", b.hideOnFullscreenVideo)
    putInt("hide_kmh", b.hideAboveKmh ?: 0)
}

private fun SceneStep.text(): String = when (this) {
    is SceneStep.Launch -> listOf("L", app.text(), screen.value).joinToString(",")
    is SceneStep.Mirror -> listOf("M", from.value, to.value, on).joinToString(",")
    is SceneStep.Audio -> listOf("A", screen.value, zone).joinToString(",")
}

private fun step(text: String): SceneStep? {
    val f = text.split(',')
    fun screen(i: Int) = f.getOrNull(i)?.toIntOrNull()?.takeIf { it >= 0 }?.let(::ScreenId)
    return when (f.firstOrNull()) {
        "L" -> component(f.getOrElse(1) { "" })?.let { app -> screen(2)?.let { SceneStep.Launch(app, it) } }
        "M" -> screen(1)?.let { from -> screen(2)?.let { to -> SceneStep.Mirror(from, to, f.getOrNull(3) == "true") } }
        "A" -> screen(1)?.let { s -> f.getOrNull(2)?.toIntOrNull()?.let { SceneStep.Audio(s, it) } }
        else -> null
    }
}

internal fun saveScenes(p: SharedPreferences, scenes: List<SceneCard>) = p.edit {
    putStringSet("scenes", scenes.map { card -> (listOf(card.id, card.name.en) + card.scene.steps.map { it.text() }).joinToString(FIELD) }.toSet())
}

internal fun loadScenes(p: SharedPreferences): List<SceneCard> = p.getStringSet("scenes", null).orEmpty().mapNotNull { line ->
    val f = line.split(FIELD)
    val name = f.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
    // The first-run Kids scene keeps its Arabic name and face across restarts.
    val kids = f[0] == KIDS_SCENE_ID
    SceneCard(f[0], Scene(name, f.drop(2).mapNotNull(::step)), if (kids) KIDS_SCENE_NAME else L10n(name), if (kids) McIcon.SMILE else McIcon.STAR, builtin = false)
}.sortedBy { it.id }
