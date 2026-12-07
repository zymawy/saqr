package app.mycar.platform.shell

import android.content.Context
import android.os.SystemClock
import app.mycar.core.ShizukuStartAttempt
import app.mycar.core.ShizukuStartFailure
import app.mycar.core.ShizukuStartStatus
import app.mycar.core.ShizukuStartupRetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

internal class ShizukuStartup(context: Context) {
    private val starter = LoopbackShizukuStarter(context)
    private val mutableStatus = MutableStateFlow<ShizukuStartStatus>(ShizukuStartStatus.Idle)
    val status = mutableStatus.asStateFlow()

    fun serviceUnavailable() {
        mutableStatus.value = ShizukuStartStatus.Failed(ShizukuStartFailure.SERVICE_UNAVAILABLE)
    }

    suspend fun run() {
        if (Shizuku.pingBinder()) {
            mutableStatus.value = ShizukuStartStatus.Running
            return
        }
        mutableStatus.value = ShizukuStartStatus.Starting
        val startedAt = SystemClock.elapsedRealtime()
        val deadline = startedAt + ShizukuStartupRetry.budgetMs
        val retry = ShizukuStartupRetry()
        var lastAttempt: ShizukuStartAttempt =
            ShizukuStartAttempt.Failure(ShizukuStartFailure.ADB_UNAVAILABLE, retry = true)
        while (true) {
            if (Shizuku.pingBinder()) lastAttempt = ShizukuStartAttempt.Running
            else if (SystemClock.elapsedRealtime() < deadline) lastAttempt = attempt(deadline)
            val decision = retry.after(lastAttempt, SystemClock.elapsedRealtime() - startedAt)
            mutableStatus.value = decision.status
            delay(decision.retryAfterMs ?: return)
        }
    }

    private suspend fun attempt(deadlineMs: Long): ShizukuStartAttempt {
        val result = withContext(Dispatchers.IO) {
            try {
                starter.start(deadlineMs)
            } catch (_: RuntimeException) {
                ShizukuStartAttempt.Failure(ShizukuStartFailure.ADB_UNAVAILABLE, retry = true)
            }
        }
        if (Shizuku.pingBinder()) return ShizukuStartAttempt.Running
        if (result != ShizukuStartAttempt.Running) return result
        val binderWait = minOf(8_000L, deadlineMs - SystemClock.elapsedRealtime())
        val connected = withTimeoutOrNull(binderWait) {
            while (!Shizuku.pingBinder()) delay(250)
            true
        }
        return if (connected == true) ShizukuStartAttempt.Running
        else ShizukuStartAttempt.Failure(ShizukuStartFailure.BINDER_UNAVAILABLE, retry = true)
    }
}
