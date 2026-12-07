package app.mycar.platform.install

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.File

/** Process-wide installer. A true install or uninstall return means Android accepted the request. */
class ApkInstaller internal constructor(private val context: Context) {
    private val cache = ApkCache(context)
    private val sessions = ApkPackageSessions(context)
    private val lock = Any()
    private val mutableStatus = MutableStateFlow<ApkInstallStatus>(ApkInstallStatus.Idle)
    private var busy = false
    private var prepared: Prepared? = null
    private var pending: PendingApkOperation? = null

    val status: StateFlow<ApkInstallStatus> = mutableStatus.asStateFlow()

    fun documentPickerIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType("application/*")
        .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/vnd.android.package-archive", "application/octet-stream"))

    suspend fun prepareFromUri(uri: Uri): Boolean = prepare { file ->
        runInterruptible(Dispatchers.IO) { cache.fromUri(uri, file, ::progress) }
    }

    suspend fun prepareFromFile(source: File): Boolean = prepare { file ->
        runInterruptible(Dispatchers.IO) { cache.fromFile(source, file, ::progress) }
    }

    suspend fun download(url: String): Boolean = prepare { file ->
        runInterruptible(Dispatchers.IO) { cache.download(url, file, ::progress) }
    }

    /** Publishes the private pairing URL while listening. Cancelling the caller stops the transfer. */
    suspend fun receiveFromPhone(): Boolean = prepare { file ->
        val address = PhoneUploadAddress.find(context)
        runInterruptible(Dispatchers.IO) {
            PhoneUploadServer(address).receive(file, { mutableStatus.value = ApkInstallStatus.WaitingForUpload(it) }, ::progress)
        }
    }

    suspend fun installPrepared(): Boolean = packageAction {
        val apk = synchronized(lock) { prepared } ?: throw IllegalStateException("Choose an APK first.")
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null))
            mutableStatus.value = ApkInstallStatus.UserActionRequired(settings, retryAfterAction = true)
            false
        } else {
            mutableStatus.value = ApkInstallStatus.Applying(ApkOperation.INSTALL)
            sessions.install(apk.cached, apk.details, ::recordPending)
            true
        }
    }

    suspend fun uninstall(packageName: String): Boolean = packageAction {
        mutableStatus.value = ApkInstallStatus.Applying(ApkOperation.UNINSTALL)
        sessions.uninstall(packageName, ::recordPending)
        true
    }

    fun discardPrepared(): Boolean = synchronized(lock) {
        if (busy) return false
        prepared?.cached?.file?.delete()
        prepared = null
        mutableStatus.value = ApkInstallStatus.Idle
        true
    }

    private suspend fun prepare(fetch: suspend (File) -> CachedApk): Boolean {
        if (!begin()) return false
        var temporary: File? = null
        var outcome: ApkInstallStatus? = null
        val previous = synchronized(lock) { prepared.also { prepared = null } }
        return try {
            progress(0, null)
            val file = withContext(Dispatchers.IO + NonCancellable) {
                previous?.cached?.file?.delete()
                cache.temporaryFile().also { temporary = it }
            }
            val cached = fetch(file)
            val details = runInterruptible(Dispatchers.IO) { sessions.inspect(cached) }
            synchronized(lock) { prepared = Prepared(cached, details) }
            temporary = null
            outcome = ApkInstallStatus.Ready(details)
            true
        } catch (exception: CancellationException) {
            outcome = ApkInstallStatus.Idle
            throw exception
        } catch (exception: Exception) {
            outcome = ApkInstallStatus.Failure(exception.message ?: "Could not prepare the APK.")
            false
        } finally {
            try {
                val file = temporary
                if (file != null) withContext(Dispatchers.IO + NonCancellable) { file.delete() }
            } finally {
                synchronized(lock) {
                    busy = false
                    outcome?.let { mutableStatus.value = it }
                }
            }
        }
    }

    private suspend fun packageAction(run: () -> Boolean): Boolean {
        if (!begin()) return false
        return withContext(Dispatchers.IO + NonCancellable) {
            var submitted = false
            try {
                submitted = run()
                submitted
            } catch (exception: Exception) {
                mutableStatus.value = ApkInstallStatus.Failure(exception.message ?: "Android rejected the package operation.")
                false
            } finally {
                if (!submitted) synchronized(lock) { clearPending() }
            }
        }
    }

    private fun begin(): Boolean = synchronized(lock) {
        if (busy) return false
        busy = true
        true
    }

    private fun progress(bytes: Long, total: Long?) {
        mutableStatus.value = ApkInstallStatus.Progress(bytes, total)
    }

    private fun recordPending(operation: PendingApkOperation) = synchronized(lock) { pending = operation }

    internal fun onStatus(intent: Intent): Unit = synchronized(lock) {
        val operation = pending ?: return@synchronized
        if (intent.action != ApkPackageSessions.ACTION_RESULT || intent.data != operation.identity) return@synchronized
        if (operation.sessionId != null && intent.hasExtra(PackageInstaller.EXTRA_SESSION_ID) &&
            intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != operation.sessionId
        ) return@synchronized
        if (intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)?.let { it != operation.packageName } == true) {
            return@synchronized
        }
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val action = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                if (action != null) {
                    mutableStatus.value = ApkInstallStatus.UserActionRequired(action, retryAfterAction = false)
                } else {
                    clearPending()
                    mutableStatus.value = ApkInstallStatus.Failure("Android did not supply a confirmation intent.")
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                if (operation.operation == ApkOperation.INSTALL) {
                    prepared?.cached?.file?.delete()
                    prepared = null
                }
                clearPending()
                mutableStatus.value = ApkInstallStatus.Success(operation.packageName, operation.operation)
            }
            else -> {
                val reason = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Android rejected the package operation."
                clearPending()
                mutableStatus.value = ApkInstallStatus.Failure(reason)
            }
        }
    }

    private fun clearPending() {
        pending?.callback?.cancel()
        pending = null
        busy = false
    }

    private data class Prepared(val cached: CachedApk, val details: ApkDetails)
}
