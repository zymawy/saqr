package app.mycar.ui.components

import app.mycar.core.MediaAction
import app.mycar.ui.i18n.k

internal val MEDIA_NEEDS_SHIZUKU = k("Media controls need Shizuku.")
internal val MEDIA_FAILED = k("The media command could not be sent.")

internal val MediaAction.label: String get() = when (this) {
    MediaAction.PREVIOUS -> k("Previous")
    MediaAction.PLAY_PAUSE -> k("Play / pause")
    MediaAction.NEXT -> k("Next")
}

internal val MediaAction.icon: McIcon get() = when (this) {
    MediaAction.PREVIOUS -> McIcon.PREV
    MediaAction.PLAY_PAUSE -> McIcon.PLAY_PAUSE
    MediaAction.NEXT -> McIcon.NEXT
}
