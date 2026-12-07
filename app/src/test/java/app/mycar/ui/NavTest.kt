package app.mycar.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavTest {
    @Test
    fun `back walks the history, then Home, then reports nowhere to go`() {
        val nav = Nav()
        assertFalse(nav.canGoBack)
        nav.go(Route.MOVER)
        nav.go(Route.SOUND)
        assertTrue(nav.back())
        assertEquals(Route.MOVER, nav.route)
        assertTrue(nav.back())
        assertEquals(Route.HOME, nav.route)
        assertFalse(nav.back())
    }

    @Test
    fun `back closes an overlay before leaving the page`() {
        val nav = Nav()
        nav.go(Route.DASH)
        nav.openGrid()
        assertTrue(nav.back())
        assertFalse(nav.gridOpen)
        assertEquals(Route.DASH, nav.route)
    }

    @Test
    fun `opening the grid closes the menu and the sheet`() {
        val nav = Nav()
        nav.menuOpen = true
        nav.sheetOpen = true
        nav.openGrid()
        assertFalse(nav.menuOpen || nav.sheetOpen)
        assertTrue(nav.gridOpen)
    }

    @Test
    fun `closing an app returns to Home and back never reopens it`() {
        val nav = Nav()
        nav.go(Route.APPS)
        nav.openApp("a")
        assertEquals(Route.APP, nav.route)
        nav.go(Route.SETTINGS)
        assertEquals("a", nav.closeApp())
        assertNull(nav.closeApp())
        assertTrue(nav.back())
        assertEquals(Route.APPS, nav.route)
    }

    @Test
    fun `opening a trip switches to the trips tab`() {
        val nav = Nav()
        nav.openTrip("t1")
        assertEquals(Route.DASH, nav.route)
        assertEquals(DashTab.TRIPS, nav.dashTab)
        assertEquals("t1", nav.tripId)
    }

    @Test
    fun `tabs are the six top pages`() {
        assertEquals(6, Route.TABS.size)
        assertFalse(Route.APP in Route.TABS)
        assertFalse(Route.PLAYER in Route.TABS)
    }

    @Test
    fun `the player returns to Home when dismissed`() {
        val nav = Nav()
        nav.go(Route.PLAYER)
        assertTrue(nav.back())
        assertEquals(Route.HOME, nav.route)
    }
}
