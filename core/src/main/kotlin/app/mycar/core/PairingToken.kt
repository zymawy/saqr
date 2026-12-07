package app.mycar.core

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** An in-memory QR credential. Treat [qrValue] as a secret. */
class PairingToken private constructor(val qrValue: String, private val expiry: TimeMark) {
    private val encodedValue = qrValue.encodeToByteArray()
    private var consumed = false

    /** Checks whether a pairing page can be opened without consuming the upload token. */
    @Synchronized
    fun matches(candidate: String): Boolean = matchesUnused(candidate)

    /** Matches and consumes the token atomically. Failed guesses leave the token usable. */
    @Synchronized
    fun verify(candidate: String): Boolean {
        val matches = matchesUnused(candidate)
        if (matches) consumed = true
        return matches
    }

    private fun matchesUnused(candidate: String): Boolean =
        !consumed && !expiry.hasPassedNow() && candidate.length == qrValue.length &&
            MessageDigest.isEqual(encodedValue, candidate.encodeToByteArray())

    companion object {
        private const val TOKEN_BYTES = 32
        private val random = SecureRandom()

        /** Uses a monotonic clock by default. Supply a monotonic time source when overriding it. */
        fun generate(
            ttl: Duration = 5.minutes,
            timeSource: TimeSource = TimeSource.Monotonic,
        ): PairingToken {
            require(ttl.isPositive() && ttl.isFinite()) { "Pairing token lifetime must be positive and finite" }
            val bytes = ByteArray(TOKEN_BYTES)
            random.nextBytes(bytes)
            val value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
            return PairingToken(value, timeSource.markNow() + ttl)
        }
    }
}
