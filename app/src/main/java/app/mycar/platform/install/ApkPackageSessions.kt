package app.mycar.platform.install

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import app.mycar.core.copyApkPayload
import java.io.IOException
import java.util.UUID

internal class ApkPackageSessions(private val context: Context) {
    private val packages get() = context.packageManager
    private val installer get() = packages.packageInstaller

    fun inspect(apk: CachedApk): ApkDetails {
        val info = packages.getPackageArchiveInfo(apk.file.absolutePath, PackageManager.PackageInfoFlags.of(0))
            ?: throw IOException("Android could not read this APK.")
        requireEditablePackage(info.packageName, mustBeInstalled = false)
        return ApkDetails(info.packageName, apk.name, apk.payload.byteCount, apk.payload.sha256)
    }

    fun install(apk: CachedApk, details: ApkDetails, onPending: (PendingApkOperation) -> Unit) {
        requireEditablePackage(details.packageName, mustBeInstalled = false)
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(details.packageName)
            setSize(details.byteCount)
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
        val id = installer.createSession(params)
        var committed = false
        try {
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, details.byteCount).use { output ->
                    val copied = apk.file.inputStream().use { copyApkPayload(it, output, expectedBytes = details.byteCount) }
                    if (copied.sha256 != details.sha256) throw IOException("The staged APK changed before installation.")
                    session.fsync(output)
                }
                val pending = callback(details.packageName, ApkOperation.INSTALL, id)
                onPending(pending)
                session.commit(pending.callback.intentSender)
                committed = true
            }
        } finally {
            if (!committed) {
                try {
                    installer.abandonSession(id)
                } catch (_: IllegalStateException) {
                    // The platform can end the session before we reach the cleanup path.
                }
            }
        }
    }

    fun uninstall(packageName: String, onPending: (PendingApkOperation) -> Unit) {
        requireEditablePackage(packageName, mustBeInstalled = true)
        val pending = callback(packageName, ApkOperation.UNINSTALL, null)
        onPending(pending)
        installer.uninstall(packageName, pending.callback.intentSender)
    }

    private fun requireEditablePackage(packageName: String, mustBeInstalled: Boolean) {
        require(packageName.isNotBlank() && packageName != context.packageName) { "Saqr cannot modify its own package." }
        val flags = PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong())
        val existing = try {
            packages.getApplicationInfo(packageName, flags)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        require(existing == null || existing.flags and SYSTEM_FLAGS == 0) { "System packages cannot be modified." }
        if (mustBeInstalled) {
            require(existing != null && existing.flags and ApplicationInfo.FLAG_INSTALLED != 0) {
                "The package is not installed for this user."
            }
        }
    }

    private fun callback(packageName: String, operation: ApkOperation, sessionId: Int?): PendingApkOperation {
        val identity = Uri.fromParts("saqr-apk-result", UUID.randomUUID().toString(), null)
        val intent = Intent(context, ApkInstallReceiver::class.java).setAction(ACTION_RESULT).setData(identity)
        val callback = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_MUTABLE)
        return PendingApkOperation(identity, packageName, operation, sessionId, callback)
    }

    companion object {
        internal const val ACTION_RESULT = "app.mycar.APK_OPERATION_RESULT"
        private const val SYSTEM_FLAGS = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
    }
}

internal data class PendingApkOperation(
    val identity: Uri,
    val packageName: String,
    val operation: ApkOperation,
    val sessionId: Int?,
    val callback: PendingIntent,
)
