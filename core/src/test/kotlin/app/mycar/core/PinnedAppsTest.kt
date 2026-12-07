package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PinnedAppsTest {
    private val maps = AppComponent("app.test.maps", "app.test.maps.MainActivity")
    private val navigation = AppComponent("app.test.maps", "app.test.maps.RouteActivity")
    private val music = AppComponent("app.test.music", "app.test.music.MainActivity")
    private val video = AppComponent("app.test.video", "app.test.video.MainActivity")

    @Test
    fun `restores the first occurrence of each launcher component in saved order`() {
        val saved = mutableListOf(maps, music, maps, navigation)
        val pins = PinnedApps(saved)

        saved.clear()

        assertEquals(listOf(maps, music, navigation), pins.ordered)
    }

    @Test
    fun `pin appends once and unpin preserves the order of the remaining apps`() {
        val original = PinnedApps(listOf(maps, music))

        val updated = original.pin(video).pin(maps).unpin(music).unpin(music)

        assertEquals(listOf(maps, video), updated.ordered)
        assertEquals(listOf(maps, music), original.ordered)
    }

    @Test
    fun `move uses the final index in either direction`() {
        val original = PinnedApps(listOf(maps, music, video))

        val movedToEnd = original.move(maps, 2)
        val movedToFront = movedToEnd.move(video, 0)

        assertEquals(listOf(music, video, maps), movedToEnd.ordered)
        assertEquals(listOf(video, music, maps), movedToFront.ordered)
    }

    @Test
    fun `moving an absent pin or using an invalid index fails explicitly`() {
        val pins = PinnedApps(listOf(maps, music))

        assertFailsWith<IllegalArgumentException> { pins.move(video, 0) }
        assertFailsWith<IllegalArgumentException> { pins.move(maps, -1) }
        assertFailsWith<IllegalArgumentException> { pins.move(maps, 2) }
    }
}
