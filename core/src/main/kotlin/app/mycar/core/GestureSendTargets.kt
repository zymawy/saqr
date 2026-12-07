package app.mycar.core

/**
 * Where a two-finger swipe on the main screen sends the app in front. By default: up to the driver
 * strip (2), down to the roof (5), left to the rear (4), right back to main (0).
 */
data class GestureSendTargets(
    val up: ScreenId = ScreenId(2),
    val down: ScreenId = ScreenId(5),
    val left: ScreenId = ScreenId(4),
    val right: ScreenId = ScreenId(0),
) {
    fun screenFor(direction: SwipeDirection): ScreenId = when (direction) {
        SwipeDirection.UP -> up
        SwipeDirection.DOWN -> down
        SwipeDirection.LEFT -> left
        SwipeDirection.RIGHT -> right
    }
}
