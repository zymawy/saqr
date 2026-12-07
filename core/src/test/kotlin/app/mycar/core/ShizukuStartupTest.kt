package app.mycar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShizukuStartupTest {
    @Test
    fun resolvesOnlyTheInstalledBaseApkEvenWithSplitPackages() {
        val root = "/data/app/~~cQVOFzZH8TCDYGUZo_kQfw==/moe.shizuku.privileged.api-_Zyf8tPjueambs7GWqkpcQ=="
        val base = "$root/base.apk"
        val paths = "package:$base\r\npackage:$root/split_config.arm64_v8a.apk\r\n"
        assertEquals("$root/lib/arm64/libshizuku.so", ShizukuStartCommand.resolve(paths, base))
        assertEquals("/system/bin/pm path moe.shizuku.privileged.api", ShizukuStartCommand.packageQuery)
    }

    @Test
    fun rejectsMismatchDuplicatesAndShellMetacharacters() {
        val base = "/data/app/moe.shizuku.privileged.api-signingId/base.apk"
        assertNull(ShizukuStartCommand.resolve("package:$base\npackage:$base", base))
        assertNull(ShizukuStartCommand.resolve("package:$base", base.replace("signingId", "replacementId")))
        val invalid = listOf(
            "/data/local/tmp/moe.shizuku.privileged.api-signed/base.apk",
            "/data/app/other.signed-package/base.apk",
            "/data/app/moe.shizuku.privileged.api-x;whoami/base.apk",
            "/data/app/moe.shizuku.privileged.api-x/../base.apk",
            "/data/app/moe.shizuku.privileged.api-x dollar/base.apk",
        )
        invalid.forEach { assertNull(ShizukuStartCommand.resolve("package:$it", it), it) }
    }

    @Test
    fun backoffCapsAtTenSecondsAndStopsAtTheBootDeadline() {
        val retry = ShizukuStartupRetry()
        val unavailable = ShizukuStartAttempt.Failure(ShizukuStartFailure.ADB_UNAVAILABLE, retry = true)
        val delays = listOf(0L, 1_000L, 3_000L, 7_000L, 15_000L, 25_000L)
            .map { retry.after(unavailable, it).retryAfterMs }
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 10_000L, 10_000L), delays)
        assertEquals(1_000L, retry.after(unavailable, 119_000L).retryAfterMs)
        assertEquals(
            ShizukuStartupRetry.Decision(ShizukuStartStatus.Failed(ShizukuStartFailure.ADB_UNAVAILABLE)),
            retry.after(unavailable, 120_000L),
        )
    }

    @Test
    fun approvalSurvivesReconnectUntilBinderArrivesOrAnotherFailureIsKnown() {
        val retry = ShizukuStartupRetry()
        val approval = ShizukuStartAttempt.ApprovalRequired
        val unavailable = ShizukuStartAttempt.Failure(ShizukuStartFailure.ADB_UNAVAILABLE, retry = true)
        assertEquals(ShizukuStartStatus.ApprovalRequired, retry.after(approval, 1_000L).status)
        assertEquals(ShizukuStartStatus.ApprovalRequired, retry.after(unavailable, 2_000L).status)
        assertEquals(ShizukuStartupRetry.Decision(ShizukuStartStatus.ApprovalRequired), retry.after(approval, 120_000L))
        assertEquals(
            ShizukuStartupRetry.Decision(ShizukuStartStatus.Running),
            retry.after(ShizukuStartAttempt.Running, 120_500L),
        )
        val binderUnavailable = ShizukuStartAttempt.Failure(ShizukuStartFailure.BINDER_UNAVAILABLE, retry = true)
        assertEquals(ShizukuStartStatus.Starting, retry.after(binderUnavailable, 3_000L).status)
    }

    @Test
    fun failsImmediatelyWhenTheManagerSignatureDoesNotMatch() {
        val reason = ShizukuStartFailure.SIGNER_UNRECOGNIZED
        assertEquals(
            ShizukuStartupRetry.Decision(ShizukuStartStatus.Failed(reason)),
            ShizukuStartupRetry().after(ShizukuStartAttempt.Failure(reason, retry = false), 100),
        )
    }
}
