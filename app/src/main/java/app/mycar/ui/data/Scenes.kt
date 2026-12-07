package app.mycar.ui.data

import app.mycar.core.AppComponent
import app.mycar.core.Scene
import app.mycar.core.SceneExecutor
import app.mycar.core.SceneOutcome
import app.mycar.core.ScenePort
import app.mycar.core.SceneStep
import app.mycar.ui.components.McIcon
import app.mycar.ui.i18n.L10n
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** What is on each screen now, as scene steps. Sound is included only while the car lets apps route it. */
fun currentSteps(screens: ScreensState, sound: SoundState, apps: List<CarApp>): List<SceneStep> {
    val byId = apps.associateBy { it.id }
    val launches = screens.appOn.mapNotNull { (screen, appId) -> byId[appId]?.let { SceneStep.Launch(it.component, screen) } }
    val audio = if (sound.blockedReason == null) sound.zones.map { (screen, zone) -> SceneStep.Audio(screen, zone.ordinal) } else emptyList()
    return launches + audio
}

/** Scenes kept in memory and run through core's [SceneExecutor] on any [ScenePort]. [onChange] lets the owner persist them. */
class PortSceneController(
    port: ScenePort,
    private val current: () -> List<SceneStep>,
    initial: List<SceneCard> = emptyList(),
    private val onChange: (List<SceneCard>) -> Unit = {},
) : SceneController {
    override val scenes = MutableStateFlow(initial)
    private val executor = SceneExecutor(port)

    override fun activate(sceneId: String): List<String> {
        val card = scenes.value.firstOrNull { it.id == sceneId } ?: return emptyList()
        return executor.execute(card.scene).mapNotNull { (it.outcome as? SceneOutcome.Failure)?.reason }.distinct()
    }

    override fun saveCurrent(name: String) {
        val taken = scenes.value.map { it.id }.toSet()
        val id = generateSequence(0) { it + 1 }.map { "user$it" }.first { it !in taken }
        scenes.update { it + SceneCard(id, Scene(name, current()), L10n(name), McIcon.STAR, builtin = false) }
        onChange(scenes.value)
    }

    /** Adds a ready-made scene, such as the first-run Kids scene. */
    fun add(card: SceneCard) {
        scenes.update { it + card }
        onChange(scenes.value)
    }

    override fun delete(sceneId: String) {
        scenes.update { list -> list.filterNot { it.id == sceneId && !it.builtin } }
        onChange(scenes.value)
    }
}

/** Apps the user installed and can launch: what the menu and the scenes start from. */
fun userApps(apps: List<CarApp>): List<CarApp> = apps.filter { it.installed && !it.system }

/** Pins for a fresh install: the user's own apps, up to the menu's limit. */
fun defaultPins(apps: List<CarApp>): List<AppComponent> = userApps(apps).take(MAX_PINS).map { it.component }

const val KIDS_SCENE_ID = "kids"
val KIDS_SCENE_NAME = L10n("Kids", "الأطفال")

// ponytail: picks the video app by its name; the user can delete this scene and save their own from Sound and scenes.
private val VIDEO_APP = Regex("kids|tube|plex|video|tv", RegexOption.IGNORE_CASE)

/** The default Kids scene: a video app on the Roof screen only. No sound step, the car has no audio zones. Null with no user apps. */
fun kidsScene(apps: List<CarApp>): SceneCard? {
    val mine = userApps(apps)
    val app = mine.firstOrNull { VIDEO_APP.containsMatchIn(it.name.en) } ?: mine.firstOrNull() ?: return null
    return SceneCard(KIDS_SCENE_ID, Scene(KIDS_SCENE_NAME.en, listOf(SceneStep.Launch(app.component, Screens.ROOF))), KIDS_SCENE_NAME, McIcon.SMILE, builtin = false)
}
