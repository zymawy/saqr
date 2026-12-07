package app.mycar.platform.install

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.mycar.SaqrApplication

class ApkInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as SaqrApplication).apkInstaller.onStatus(intent)
    }
}
