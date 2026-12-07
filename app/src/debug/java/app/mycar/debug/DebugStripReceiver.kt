package app.mycar.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.mycar.SaqrApplication
import app.mycar.core.MediaAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Debug builds only: `adb shell am broadcast -a app.mycar.DEBUG_STRIP -p app.mycar` runs the swipe-up path; add `--ez back true` for the swipe-right return, `--ez running true` to list running apps, `--es close <pkg>` to close one, `--es media NEXT|PREVIOUS|PLAY_PAUSE`. */
class DebugStripReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SaqrApplication
        val done = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            try {
                val closePkg = intent.getStringExtra("close")
                val outcome: Any = when {
                    intent.getStringExtra("media") != null ->
                        "media ${intent.getStringExtra("media")} -> " +
                            app.shizukuShell.media(MediaAction.valueOf(intent.getStringExtra("media")!!))
                    intent.getBooleanExtra("running", false) -> app.shizukuShell.runningApps().toString()
                    closePkg != null -> "close $closePkg -> ${app.appCloser.close(closePkg)}"
                    intent.getBooleanExtra("back", false) -> app.middleStrip.returnForeground()
                    else -> app.middleStrip.sendForeground()
                }
                Log.i("SAQR_GESTURE", "debug strip send -> $outcome")
            } finally {
                done.finish()
            }
        }
    }
}
