package app.mycar.core

enum class ButtonVisibility { SHOWN, FADED, HIDDEN }

interface ButtonVisibilityController {
    val visibility: ButtonVisibility

    fun setVisibility(visibility: ButtonVisibility)

    /** Delivers the current visibility and subsequent changes until the subscription is closed. */
    fun observeVisibility(observer: (ButtonVisibility) -> Unit): AutoCloseable
}
