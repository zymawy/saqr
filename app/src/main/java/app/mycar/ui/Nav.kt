package app.mycar.ui

import app.mycar.core.ScreenId
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.mycar.ui.components.McIcon
import app.mycar.ui.i18n.k

enum class Route(val title: String, val icon: McIcon) {
    HOME(k("Home"), McIcon.HOME),
    MOVER(k("Move screens"), McIcon.MIRROR),
    SOUND(k("Sound"), McIcon.SPEAKER),
    APPS(k("Apps"), McIcon.DOWNLOAD),
    DASH(k("My car"), McIcon.CAR),
    SETTINGS(k("Settings"), McIcon.SLIDERS),

    PLAYER(k("Saqr Player"), McIcon.FALCON),

    /** Stand-in for a launched app window. Not a tab. */
    APP("", McIcon.GRID),
    ;

    companion object {
        val TABS = entries.filterNot { it == APP || it == PLAYER }
    }
}

enum class DashTab(val title: String, val icon: McIcon) {
    TODAY(k("Today"), McIcon.CLOCK),
    TRIPS(k("Trips"), McIcon.ROUTE),
    FUEL(k("Fuel log"), McIcon.FUEL),
    COST(k("Cost and idle"), McIcon.COIN),
    HEALTH(k("Health"), McIcon.TIRE),
    SERVICE(k("Service"), McIcon.WRENCH),
    OFFROAD(k("Off-road"), McIcon.MOUNTAIN),
}

/**
 * Where the user is: top tab, overlays, the open app. Same rules as the mockup.
 * ponytail: plain remembered state, lost if the activity is recreated. Make it saveable when that matters.
 */
@Stable
class Nav {
    var route by mutableStateOf(Route.HOME)
        private set
    var openApp by mutableStateOf<String?>(null)
        private set
    var gridOpen by mutableStateOf(false)
    var menuOpen by mutableStateOf(false)
    var sheetOpen by mutableStateOf(false)

    /** The app the send sheet is for, or null for whatever is in front on the main screen. */
    var sendApp by mutableStateOf<String?>(null)
        private set
    var dashTab by mutableStateOf(DashTab.TODAY)
    var tripId by mutableStateOf<String?>(null)
    private val history = ArrayDeque<Route>()

    private val overlayOpen: Boolean get() = gridOpen || sheetOpen || menuOpen || mirrorOpen || hideAsk || runningOpen || pickFor != null || elsewhereApp != null
    val canGoBack: Boolean get() = route != Route.HOME || overlayOpen

    private fun closeOverlays() {
        gridOpen = false
        menuOpen = false
        sheetOpen = false
        elsewhereApp = null
        pickFor = null
        mirrorOpen = false
        hideAsk = false
        runningOpen = false
    }

    fun go(target: Route) {
        if (route != target) history.addLast(route)
        closeOverlays()
        route = target
    }

    /** An app the user asked for that is already showing on another screen: the sheet asks what to do. */
    var elsewhereApp by mutableStateOf<String?>(null)

    /** The screen the user is choosing an app for, from a Cabin card. */
    var pickFor by mutableStateOf<ScreenId?>(null)

    /** The "Mirror Main to" choice, reached from the floating launcher. */
    var mirrorOpen by mutableStateOf(false)
        private set

    fun openMirror() {
        closeOverlays()
        mirrorOpen = true
    }

    fun closeMirror() {
        mirrorOpen = false
    }

    /** The "Hide the Saqr button?" question, asked before the button is hidden from Settings. */
    var hideAsk by mutableStateOf(false)

    /** The Running apps sheet. */
    var runningOpen by mutableStateOf(false)

    fun openSend(appId: String? = null) {
        closeOverlays()
        sendApp = appId
        sheetOpen = true
    }

    fun openGrid() {
        closeOverlays()
        gridOpen = true
    }

    fun openApp(appId: String) {
        openApp = appId
        go(Route.APP)
    }

    fun openTrip(id: String) {
        tripId = id
        dashTab = DashTab.TRIPS
        if (route != Route.DASH) go(Route.DASH)
    }

    fun home() {
        openApp = null
        go(Route.HOME)
    }

    /** Closes the open app and returns its id, or null when none was open. */
    fun closeApp(): String? {
        val closed = openApp
        openApp = null
        closeOverlays()
        if (route == Route.APP) route = Route.HOME
        return closed
    }

    /** Steps back: overlay first, then the previous tab, then Home. False when already on Home. */
    fun back(): Boolean {
        if (overlayOpen) {
            closeOverlays()
            return true
        }
        if (route == Route.APP) openApp = null
        var previous = history.removeLastOrNull()
        while (previous == Route.APP) previous = history.removeLastOrNull()
        route = previous ?: if (route != Route.HOME) Route.HOME else return false
        return true
    }
}
