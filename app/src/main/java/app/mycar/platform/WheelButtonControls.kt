package app.mycar.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface WheelLearning {
    data object Idle : WheelLearning
    data object Waiting : WheelLearning
    data class Learned(val code: Int) : WheelLearning
}

/** A learning press is used only to identify the button. */
class WheelButtonControls internal constructor(val available: StateFlow<Boolean>) {
    private val mutableLearning = MutableStateFlow<WheelLearning>(WheelLearning.Idle)
    val learning = mutableLearning.asStateFlow()

    fun learn() {
        if (available.value) mutableLearning.value = WheelLearning.Waiting
    }

    fun stopLearning() {
        mutableLearning.value = WheelLearning.Idle
    }

    internal fun learnPress(code: Int): Boolean = mutableLearning.compareAndSet(WheelLearning.Waiting, WheelLearning.Learned(code))
}
