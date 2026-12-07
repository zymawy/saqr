package app.mycar.platform.install

import android.content.Intent

enum class ApkOperation { INSTALL, UNINSTALL }

data class ApkDetails(val packageName: String, val fileName: String, val byteCount: Long, val sha256: String)

sealed interface ApkInstallStatus {
    data object Idle : ApkInstallStatus
    data class Progress(val bytes: Long, val totalBytes: Long?) : ApkInstallStatus
    class WaitingForUpload(val url: String) : ApkInstallStatus
    data class Ready(val apk: ApkDetails) : ApkInstallStatus
    data class Applying(val operation: ApkOperation) : ApkInstallStatus

    /** The UI opens this intent. Retry install afterward only when [retryAfterAction] is true. */
    data class UserActionRequired(val intent: Intent, val retryAfterAction: Boolean) : ApkInstallStatus
    data class Success(val packageName: String, val operation: ApkOperation) : ApkInstallStatus
    data class Failure(val reason: String) : ApkInstallStatus
}
