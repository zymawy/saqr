package app.mycar.core

@JvmInline
value class ScreenId(val value: Int) {
    init {
        require(value >= 0) { "Screen ID must be nonnegative" }
    }
}

data class ScreenSpec(val id: ScreenId, val name: String) {
    init {
        require(name.isNotBlank()) { "Screen name must not be blank" }
    }
}

class DisplayRegistry(nameOverrides: Map<ScreenId, String> = emptyMap()) {
    private val names = defaultNames + nameOverrides

    init {
        require(names.values.none(String::isBlank)) { "Screen names must not be blank" }
    }

    fun resolve(id: ScreenId): ScreenSpec = ScreenSpec(id, names[id] ?: "Display ${id.value}")

    /** Resolves the current display IDs in the order supplied by the caller. */
    fun resolveAll(ids: Iterable<ScreenId>): List<ScreenSpec> = ids.distinct().map(::resolve)

    private companion object {
        val defaultNames = mapOf(
            ScreenId(0) to "Main",
            ScreenId(2) to "Driver strip",
            ScreenId(3) to "Passenger strip",
            ScreenId(4) to "Rear",
            ScreenId(5) to "Roof",
        )
    }
}
