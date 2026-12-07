package app.mycar.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.mycar.platform.shell.ShizukuStartService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) ShizukuStartService.request(context)
        // An app update kills the overlay service too, so restart it then as well as after boot.
        val restart = intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (restart && OverlayHost.isEnabled(context)) {
            OverlayHost.start(context)
        }
    }
}
