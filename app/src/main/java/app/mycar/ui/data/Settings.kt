package app.mycar.ui.data

import app.mycar.cardata.FuelGrade
import app.mycar.core.AppComponent
import app.mycar.core.LongBarRegion
import app.mycar.core.LongBarRegions
import app.mycar.core.LongBarZoom
import app.mycar.core.PinnedApps
import app.mycar.core.WheelAction
import app.mycar.ui.components.McIcon
import app.mycar.ui.format.Units
import app.mycar.ui.i18n.L10n
import app.mycar.ui.i18n.Lang
import app.mycar.ui.i18n.k
import app.mycar.ui.menu.ButtonFace
import app.mycar.ui.menu.IdleFade
import app.mycar.ui.menu.MenuSide
import app.mycar.ui.menu.MenuStyle
import java.math.BigDecimal

enum class IconSize(val label: String, val size: Float) { S("Small", 80f), M("Medium", 96f), L("Large", 112f) }

/** What is behind Home. */
enum class Wallpaper { GRADIENT, PHOTO }

/** System toggles. All off by default; each one is confirmed with its warning and its undo steps. */
enum class SystemToggle(val icon: McIcon, val title: String, val warn: String, val undo: String, val danger: Boolean) {
    BRIGHTNESS(
        McIcon.SUN, k("Brightness control"),
        k("Overrides the car auto brightness. A screen that is too dark at night is a safety risk."),
        k("Switch this off here, then set brightness to Auto in the stock display settings."), false,
    ),
    CLOCK(
        McIcon.CLOCK, k("Clock sync"),
        k("Sets the car clock from network time. A wrong source puts the clock hours off."),
        k("Switch this off here, then set the time in the stock Settings, Date and time."), false,
    ),
    ADAS_MUTE(
        McIcon.BELL, k("ADAS voice mute"),
        k("Silences lane and collision voice warnings. Warning icons stay on the cluster. Not recommended."),
        k("Switch this off. Voice warnings return at once."), true,
    ),
    PEDESTRIAN_SOUND(
        McIcon.SPEAKER, k("Pedestrian alert sound"),
        k("Mutes the outside sound that warns people near the car at low speed. Not recommended, it protects people outside."),
        k("Switch this off. The sound returns at once."), true,
    ),
}

const val MIN_PINS = 4
const val MAX_PINS = 6
val PRICE_STEP: BigDecimal = BigDecimal("0.01")

data class Settings(
    val nickname: L10n = L10n("Saqr", "صقر"),
    val appName: L10n = L10n("Saqr", "صقر"),
    val wallpaper: Wallpaper = Wallpaper.GRADIENT,
    val photoUri: String? = null,
    val accent: Long = 0xFFE8A33D,
    val dark: Boolean = true,
    val lang: Lang = Lang.EN,
    val menuSide: MenuSide = MenuSide.LEFT,
    val menuStyle: MenuStyle = MenuStyle.COMPACT,
    val iconSize: IconSize = IconSize.M,
    val pins: PinnedApps = PinnedApps(),
    val units: Units = Units(),
    val prices: Map<FuelGrade, BigDecimal> = mapOf(FuelGrade.OCTANE_91 to BigDecimal("2.18"), FuelGrade.OCTANE_95 to BigDecimal("2.33")),
    val grade: FuelGrade = FuelGrade.OCTANE_91,
    val toggles: Set<SystemToggle> = emptySet(),
    /** Darkens the screen a little behind the open launcher. Off: what is on screen stays as it is. */
    val dimBehindMenu: Boolean = false,
    val longBar: LongBarRegion = LongBarRegions.default,
    val longBarZoom: LongBarZoom = LongBarZoom.default,
    val wheelActions: Map<Int, WheelAction> = emptyMap(),
) {
    val price: BigDecimal get() = prices[grade] ?: BigDecimal.ZERO
}

val FuelGrade.label: String get() = if (this == FuelGrade.OCTANE_91) "91" else "95"

sealed interface PinChange {
    data class Changed(val settings: Settings) : PinChange
    data object TooFew : PinChange
    data object TooMany : PinChange
}

/** Pins or unpins [app], keeping the menu between [MIN_PINS] and [MAX_PINS] apps. */
fun Settings.togglePin(app: AppComponent): PinChange {
    val pinned = app in pins.ordered
    return when {
        pinned && pins.ordered.size <= MIN_PINS -> PinChange.TooFew
        !pinned && pins.ordered.size >= MAX_PINS -> PinChange.TooMany
        pinned -> PinChange.Changed(copy(pins = pins.unpin(app)))
        else -> PinChange.Changed(copy(pins = pins.pin(app)))
    }
}

fun Settings.stepPrice(grade: FuelGrade, up: Boolean): Settings {
    val current = prices[grade] ?: BigDecimal.ZERO
    val next = (if (up) current + PRICE_STEP else current - PRICE_STEP).max(BigDecimal.ZERO)
    return copy(prices = prices + (grade to next))
}

/** Ways to bring a hidden floating button back. */
enum class ShowMethod(val title: String, val hint: String, val icon: McIcon) {
    CORNER_DOUBLE_TAP(k("Corner double-tap"), k("Double-tap the chosen screen corner"), McIcon.TURN),
    EDGE_SWIPE(k("Edge swipe"), k("Swipe in from the left edge"), McIcon.CHEV),
    WHEEL_KEY(k("Steering wheel key"), k("Press the mapped steering wheel key"), McIcon.GAUGE),
    NOTIFICATION(k("Notification"), k("Tap Show in the Saqr notification"), McIcon.BELL),
}

enum class Corner(val label: String) {
    TOP_LEFT(k("Top left")), TOP_RIGHT(k("Top right")), BOTTOM_LEFT(k("Bottom left")), BOTTOM_RIGHT(k("Bottom right")),
}

const val DEFAULT_HIDE_SPEED_KMH = 100

data class ButtonPrefs(
    val hidden: Boolean = false,
    val showWith: Set<ShowMethod> = setOf(ShowMethod.CORNER_DOUBLE_TAP, ShowMethod.EDGE_SWIPE, ShowMethod.NOTIFICATION),
    val corner: Corner = Corner.TOP_LEFT,
    /** Seconds without a touch before the collapsed button goes faint, and how solid it then is in percent (100 = no fade). */
    val idleFadeSeconds: Int = IdleFade.DEFAULT_SECONDS,
    val idleOpacity: Int = IdleFade.DEFAULT_OPACITY,
    val hideOnFullscreenVideo: Boolean = false,
    /** Null means speed never hides the button. */
    val hideAboveKmh: Int? = null,
    /** Wheel keys reach apps only through the accessibility service; set while that is off. */
    val wheelKeyBlockedReason: String? = null,
    /** True when the button is also drawn over other apps. */
    val overApps: Boolean = false,
    val face: ButtonFace = ButtonFace.SAQR,
) {
    /** The notification action can never be removed, so there is always one way back. */
    fun withMethod(method: ShowMethod, on: Boolean): ButtonPrefs = when {
        method == ShowMethod.NOTIFICATION -> this
        method == ShowMethod.WHEEL_KEY && on && wheelKeyBlockedReason != null -> this
        on -> copy(showWith = showWith + method)
        else -> copy(showWith = showWith - method)
    }
}
