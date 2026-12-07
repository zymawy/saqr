package app.mycar.ui.data

import app.mycar.core.MediaAction
import kotlinx.coroutines.flow.StateFlow

interface MediaControls {
    val mediaConnected: StateFlow<Boolean>
    suspend fun dispatchMedia(action: MediaAction): Boolean
    suspend fun nowPlayingPackage(): String?
}
