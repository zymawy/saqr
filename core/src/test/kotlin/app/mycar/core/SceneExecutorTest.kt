package app.mycar.core

import java.util.concurrent.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SceneExecutorTest {
    private val main = ScreenId(0)
    private val rear = ScreenId(4)
    private val roof = ScreenId(5)
    private val player = AppComponent("app.test.player", "app.test.player.PlayerActivity")

    @Test
    fun `forwards each step in order and reports returned and thrown failures`() {
        val launch = SceneStep.Launch(player, roof)
        val startMirror = SceneStep.Mirror(main, rear, on = true)
        val audio = SceneStep.Audio(roof, zone = 2)
        val stopMirror = SceneStep.Mirror(main, rear, on = false)
        val steps = listOf(launch, startMirror, audio, stopMirror)
        val port = RecordingPort { step ->
            when (step) {
                launch -> SceneOutcome.Failure("Display unavailable")
                startMirror -> throw SecurityException("Capture denied")
                else -> SceneOutcome.Success
            }
        }

        val result = SceneExecutor(port).execute(Scene("Movie night", steps))

        assertEquals(steps, port.received)
        assertEquals(
            listOf(
                SceneStepResult(launch, SceneOutcome.Failure("Display unavailable")),
                SceneStepResult(startMirror, SceneOutcome.Failure("Capture denied")),
                SceneStepResult(audio, SceneOutcome.Success),
                SceneStepResult(stopMirror, SceneOutcome.Success),
            ),
            result,
        )
    }

    @Test
    fun `a scene keeps the step order saved by the caller`() {
        val launch = SceneStep.Launch(player, roof)
        val editable = mutableListOf<SceneStep>(launch)
        val scene = Scene("Kids", editable)
        editable.add(SceneStep.Audio(roof, zone = 3))

        val result = SceneExecutor(RecordingPort()).execute(scene)

        assertEquals(listOf(SceneStepResult(launch, SceneOutcome.Success)), result)
    }

    @Test
    fun `empty scenes finish without invoking a port`() {
        val port = RecordingPort { error("An empty scene must not invoke the port") }

        val result = SceneExecutor(port).execute(Scene("Empty", emptyList()))

        assertTrue(result.isEmpty())
    }

    @Test
    fun `cancellation propagates and prevents later effects`() {
        val launch = SceneStep.Launch(player, roof)
        val port = RecordingPort { throw CancellationException() }
        val scene = Scene("Kids", listOf(launch, SceneStep.Audio(roof, zone = 2)))

        assertFailsWith<CancellationException> { SceneExecutor(port).execute(scene) }

        assertEquals(listOf<SceneStep>(launch), port.received)
    }

    private class RecordingPort(
        private val outcome: (SceneStep) -> SceneOutcome = { SceneOutcome.Success },
    ) : ScenePort {
        val received = mutableListOf<SceneStep>()

        override fun launch(app: AppComponent, screen: ScreenId) = record(SceneStep.Launch(app, screen))

        override fun mirror(from: ScreenId, to: ScreenId, on: Boolean) = record(SceneStep.Mirror(from, to, on))

        override fun setAudio(screen: ScreenId, zone: Int) = record(SceneStep.Audio(screen, zone))

        private fun record(step: SceneStep): SceneOutcome {
            received += step
            return outcome(step)
        }
    }
}
