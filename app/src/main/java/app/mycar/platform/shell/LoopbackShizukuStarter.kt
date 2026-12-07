package app.mycar.platform.shell

import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import app.mycar.core.ShizukuStartAttempt
import app.mycar.core.ShizukuStartCommand
import app.mycar.core.ShizukuStartFailure
import dadb.AdbAuthException
import dadb.AdbConnectException
import dadb.AdbShellPacket
import dadb.Dadb
import java.io.IOException
import java.net.SocketTimeoutException

/** The only ADB endpoint and both commands are fixed. Nothing from an Intent is sent to ADB. */
internal class LoopbackShizukuStarter(context: Context) {
    private val identity = ShizukuAdbIdentity(context)
    private val packages = context.packageManager

    fun start(deadlineMs: Long): ShizukuStartAttempt {
        val packageName = ShizukuStartCommand.packageName
        val installed = try {
            packages.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } catch (_: PackageManager.NameNotFoundException) {
            return failure(ShizukuStartFailure.PACKAGE_MISSING)
        }
        if (!packages.hasSigningCertificate(packageName, OFFICIAL_SIGNER, PackageManager.CERT_INPUT_SHA256)) {
            return failure(ShizukuStartFailure.SIGNER_UNRECOGNIZED)
        }
        val key = try {
            identity.load()
        } catch (_: Exception) {
            return failure(ShizukuStartFailure.KEY_UNAVAILABLE)
        }
        return try {
            val ioTimeoutMs = minOf(12_000L, timeLeft(deadlineMs)).toInt()
            Dadb.create(HOST, PORT, key, connectTimeout = minOf(2_000, ioTimeoutMs), socketTimeout = ioTimeoutMs).use { adb ->
                if (!adb.supportsFeature("shell_v2")) return failure(ShizukuStartFailure.ADB_UNAVAILABLE, retry = true)
                val paths = readCommand(adb, ShizukuStartCommand.packageQuery, deadlineMs, captureOutput = true)
                val command = paths?.let { ShizukuStartCommand.resolve(it, installed.sourceDir) }
                    ?: return failure(ShizukuStartFailure.INVALID_PACKAGE_PATH)
                if (readCommand(adb, command, deadlineMs, captureOutput = false) != null) ShizukuStartAttempt.Running
                else failure(ShizukuStartFailure.START_REJECTED, retry = true)
            }
        } catch (_: AdbAuthException) {
            ShizukuStartAttempt.ApprovalRequired
        } catch (error: AdbConnectException) {
            // dadb 2.0.0 wraps the socket read timeout while adbd waits for the approval dialog.
            if (error.message == "Connection handshake failed" && error.cause is SocketTimeoutException) {
                ShizukuStartAttempt.ApprovalRequired
            } else failure(ShizukuStartFailure.ADB_UNAVAILABLE, retry = true)
        } catch (_: IOException) {
            failure(ShizukuStartFailure.ADB_UNAVAILABLE, retry = true)
        }
    }

    private fun readCommand(adb: Dadb, command: String, deadlineMs: Long, captureOutput: Boolean): String? {
        timeLeft(deadlineMs)
        return adb.openShell(command).use { stream ->
            var bytes = 0
            val output = StringBuilder()
            repeat(64) {
                timeLeft(deadlineMs)
                val packet = stream.read()
                if (packet is AdbShellPacket.Exit) {
                    return if (packet.payload.singleOrNull()?.toInt() == 0) output.toString() else null
                }
                bytes += packet.payload.size
                if (bytes > 8_192) return null
                if (captureOutput && packet is AdbShellPacket.StdOut) output.append(packet.payload.decodeToString())
            }
            null
        }
    }

    private fun timeLeft(deadlineMs: Long): Long =
        (deadlineMs - SystemClock.elapsedRealtime()).takeIf { it > 0 }
            ?: throw SocketTimeoutException("Shizuku startup deadline reached")

    private fun failure(reason: ShizukuStartFailure, retry: Boolean = false) =
        ShizukuStartAttempt.Failure(reason, retry)

    private companion object {
        const val HOST = "127.0.0.1"
        const val PORT = 5555
        // apksigner certificate SHA-256 from RikkaApps/Shizuku v13.6.0 official release APK.
        val OFFICIAL_SIGNER = "268b5590e868fb08bae7e0ac413564cd1ff88f5ccff74af9dbd0dc918e30db30"
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
