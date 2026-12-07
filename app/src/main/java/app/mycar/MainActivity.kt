package app.mycar

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.mycar.platform.AndroidDisplayPort
import app.mycar.platform.OverlayHost
import app.mycar.platform.shell.ShizukuStartService
import app.mycar.ui.Nav
import app.mycar.ui.SaqrApp
import app.mycar.wiring.RealDeps

class MainActivity : ComponentActivity() {
    private lateinit var real: RealDeps
    private val nav = Nav()

    val displayPort: AndroidDisplayPort get() = real.displayPort

    override fun onCreate(savedInstanceState: Bundle?) {
        // Saqr draws under the car's own bars and never dims them; only the bar icons switch for a light page.
        val clear = Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(clear), SystemBarStyle.dark(clear))
        super.onCreate(savedInstanceState)
        // The floating button over other apps runs from the first launch, not only after a reboot or a settings visit.
        if (OverlayHost.isEnabled(this)) OverlayHost.start(this)
        real = RealDeps(this)
        open(intent)
        setContent { SaqrApp(real.deps, nav) }
        lifecycleScope.launch {
            real.deps.settings.settings.map { it.dark }.distinctUntilChanged().collect { dark ->
                val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
                barIcons(lightIcons = dark)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    override fun onStart() {
        super.onStart()
        ShizukuStartService.request(this)
    }

    override fun onResume() {
        super.onResume()
        real.onResume()
        barIcons(lightIcons = real.deps.settings.settings.value.dark)
    }

    /** White status and navigation icons over Saqr's dark pages, dark ones over the light theme, and no contrast veil. */
    private fun barIcons(lightIcons: Boolean) {
        val bars = WindowInsetsControllerCompat(window, window.decorView)
        bars.isAppearanceLightStatusBars = !lightIcons
        bars.isAppearanceLightNavigationBars = !lightIcons
        window.isNavigationBarContrastEnforced = false
    }

    override fun onDestroy() {
        real.close()
        super.onDestroy()
    }

    /** What the floating launcher asked for when it opened Saqr. */
    private fun open(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_OPEN_GRID, false)) nav.openGrid()
        if (intent.getBooleanExtra(EXTRA_OPEN_MIRROR, false)) nav.openMirror()
    }

    companion object {
        /** Set by the floating launcher's tray button: open on the all-apps grid. */
        const val EXTRA_OPEN_GRID = "app.mycar.OPEN_GRID"

        /** Set by the launcher's Mirror button: open on the choice of screen to mirror Main to. */
        const val EXTRA_OPEN_MIRROR = "app.mycar.OPEN_MIRROR"
    }
}
