package app.mycar.core

import java.util.Collections

class PinnedApps(initialOrder: List<AppComponent> = emptyList()) {
    val ordered: List<AppComponent> = Collections.unmodifiableList(initialOrder.distinct())

    fun pin(app: AppComponent): PinnedApps = if (app in ordered) this else PinnedApps(ordered + app)

    fun unpin(app: AppComponent): PinnedApps = if (app in ordered) PinnedApps(ordered - app) else this

    /** Moves an existing pin to its zero-based index in the resulting order. */
    fun move(app: AppComponent, destinationIndex: Int): PinnedApps {
        val currentIndex = ordered.indexOf(app)
        require(currentIndex >= 0) { "App is not pinned" }
        require(destinationIndex in ordered.indices) { "Destination is outside the pinned app list" }
        if (currentIndex == destinationIndex) return this

        val reordered = ordered.toMutableList()
        reordered.removeAt(currentIndex)
        reordered.add(destinationIndex, app)
        return PinnedApps(reordered)
    }
}
