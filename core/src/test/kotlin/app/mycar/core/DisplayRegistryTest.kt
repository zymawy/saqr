package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DisplayRegistryTest {
    @Test
    fun `resolves the five built in screen names from display IDs`() {
        val registry = DisplayRegistry()
        val ids = listOf(0, 2, 3, 4, 5).map(::ScreenId)

        val screens = registry.resolveAll(ids)

        assertEquals(listOf("Main", "Driver strip", "Passenger strip", "Rear", "Roof"), screens.map { it.name })
        assertEquals(ids, screens.map { it.id })
    }

    @Test
    fun `user names override defaults and can name previously unknown displays`() {
        val rear = ScreenId(4)
        val auxiliary = ScreenId(7)
        val registry = DisplayRegistry(mapOf(rear to "Passengers", auxiliary to "Auxiliary"))

        assertEquals(ScreenSpec(rear, "Passengers"), registry.resolve(rear))
        assertEquals(ScreenSpec(auxiliary, "Auxiliary"), registry.resolve(auxiliary))
        assertEquals(ScreenSpec(ScreenId(0), "Main"), registry.resolve(ScreenId(0)))
    }

    @Test
    fun `unlisted displays get a fallback and disconnected displays disappear from the list`() {
        val registry = DisplayRegistry()
        val activeIds = listOf(ScreenId(5), ScreenId(9), ScreenId(5), ScreenId(0))

        val screens = registry.resolveAll(activeIds)

        assertEquals(
            listOf(ScreenSpec(ScreenId(5), "Roof"), ScreenSpec(ScreenId(9), "Display 9"), ScreenSpec(ScreenId(0), "Main")),
            screens,
        )
    }

    @Test
    fun `blank overrides and invalid screen IDs are rejected`() {
        assertFailsWith<IllegalArgumentException> { DisplayRegistry(mapOf(ScreenId(0) to "  ")) }
        assertFailsWith<IllegalArgumentException> { ScreenId(-1) }
    }
}
