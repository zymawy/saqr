package app.mycar.core

import java.util.Collections
import java.util.concurrent.CancellationException

class Scene(val name: String, steps: List<SceneStep>) {
    val steps: List<SceneStep> = Collections.unmodifiableList(steps.toList())

    init {
        require(name.isNotBlank()) { "Scene name must not be blank" }
    }
}

sealed interface SceneStep {
    data class Launch(val app: AppComponent, val screen: ScreenId) : SceneStep
    data class Mirror(val from: ScreenId, val to: ScreenId, val on: Boolean) : SceneStep
    data class Audio(val screen: ScreenId, val zone: Int) : SceneStep
}

sealed interface SceneOutcome {
    data object Success : SceneOutcome
    data class Failure(val reason: String) : SceneOutcome
}

data class SceneStepResult(val step: SceneStep, val outcome: SceneOutcome)

interface ScenePort {
    fun launch(app: AppComponent, screen: ScreenId): SceneOutcome
    fun mirror(from: ScreenId, to: ScreenId, on: Boolean): SceneOutcome
    fun setAudio(screen: ScreenId, zone: Int): SceneOutcome
}

class SceneExecutor(private val port: ScenePort) {
    /** Runs the steps in order, preserving per-step failures and propagating cancellation. */
    fun execute(scene: Scene): List<SceneStepResult> = scene.steps.map { step ->
        val outcome = try {
            when (step) {
                is SceneStep.Launch -> port.launch(step.app, step.screen)
                is SceneStep.Mirror -> port.mirror(step.from, step.to, step.on)
                is SceneStep.Audio -> port.setAudio(step.screen, step.zone)
            }
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            throw exception
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            SceneOutcome.Failure(exception.message ?: exception.javaClass.simpleName)
        }
        SceneStepResult(step, outcome)
    }
}
