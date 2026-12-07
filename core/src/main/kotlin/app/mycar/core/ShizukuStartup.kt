package app.mycar.core

object ShizukuStartCommand {
    const val packageName = "moe.shizuku.privileged.api"
    const val packageQuery = "/system/bin/pm path $packageName"

    private val installDir = Regex(
        """/data/app/(?:~~[A-Za-z0-9_=-]+/)?moe\.shizuku\.privileged\.api-[A-Za-z0-9_=-]+""",
    )

    /** Compare with the installed package's signing-checked sourceDir before sending anything to shell. */
    fun resolve(packagePaths: String, installedBaseApk: String): String? {
        if (packagePaths.length > 8_192 || !installedBaseApk.endsWith("/base.apk")) return null
        val base = packagePaths.lineSequence().map(String::trim).filter { it.endsWith("/base.apk") }
            .singleOrNull() ?: return null
        if (base != "package:$installedBaseApk") return null
        val directory = installedBaseApk.removeSuffix("/base.apk")
        if (!installDir.matches(directory)) return null
        return "$directory/lib/arm64/libshizuku.so"
    }
}

enum class ShizukuStartFailure {
    PACKAGE_MISSING, SIGNER_UNRECOGNIZED, KEY_UNAVAILABLE, ADB_UNAVAILABLE, INVALID_PACKAGE_PATH, START_REJECTED, BINDER_UNAVAILABLE,
    SERVICE_UNAVAILABLE,
}

sealed interface ShizukuStartStatus {
    data object Idle : ShizukuStartStatus
    data object Starting : ShizukuStartStatus
    data object Running : ShizukuStartStatus
    data object ApprovalRequired : ShizukuStartStatus
    data class Failed(val reason: ShizukuStartFailure) : ShizukuStartStatus
}

sealed interface ShizukuStartAttempt {
    data object Running : ShizukuStartAttempt
    data object ApprovalRequired : ShizukuStartAttempt
    data class Failure(val reason: ShizukuStartFailure, val retry: Boolean) : ShizukuStartAttempt
}

class ShizukuStartupRetry {
    data class Decision(val status: ShizukuStartStatus, val retryAfterMs: Long? = null)

    private var backoffMs = 1_000L
    private var waitingForApproval = false

    fun after(attempt: ShizukuStartAttempt, elapsedMs: Long): Decision {
        if (attempt == ShizukuStartAttempt.Running) return Decision(ShizukuStartStatus.Running)
        if (attempt == ShizukuStartAttempt.ApprovalRequired) waitingForApproval = true
        if (attempt is ShizukuStartAttempt.Failure) {
            if (!attempt.retry) return Decision(ShizukuStartStatus.Failed(attempt.reason))
            if (attempt.reason != ShizukuStartFailure.ADB_UNAVAILABLE) waitingForApproval = false
        }
        val remaining = budgetMs - elapsedMs.coerceAtLeast(0)
        if (remaining <= 0) {
            return if (waitingForApproval) Decision(ShizukuStartStatus.ApprovalRequired)
            else Decision(ShizukuStartStatus.Failed((attempt as ShizukuStartAttempt.Failure).reason))
        }
        val delay = minOf(backoffMs, remaining)
        backoffMs = (backoffMs * 2).coerceAtMost(10_000L)
        val status = if (waitingForApproval) ShizukuStartStatus.ApprovalRequired else ShizukuStartStatus.Starting
        return Decision(status, delay)
    }

    companion object {
        const val budgetMs = 120_000L
    }
}
