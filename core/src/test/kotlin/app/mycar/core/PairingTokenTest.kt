package app.mycar.core

import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class PairingTokenTest {
    @Test
    fun `generates a URL safe credential with 32 bytes and accepts it once`() {
        val token = PairingToken.generate(timeSource = TestTimeSource())

        assertEquals(32, Base64.getUrlDecoder().decode(token.qrValue).size)
        assertFalse('=' in token.qrValue)
        assertTrue(token.verify(token.qrValue))
        assertFalse(token.verify(token.qrValue))
    }

    @Test
    fun `wrong and malformed values do not consume a token`() {
        val token = PairingToken.generate(timeSource = TestTimeSource())
        val replacement = if (token.qrValue.last() == 'A') 'B' else 'A'

        assertFalse(token.verify(token.qrValue.dropLast(1) + replacement))
        assertFalse(token.verify(token.qrValue.dropLast(1)))
        assertFalse(token.verify(token.qrValue.dropLast(1) + '\u00E9'))
        assertTrue(token.verify(token.qrValue))
    }

    @Test
    fun `expiry is exclusive at the configured lifetime`() {
        val time = TestTimeSource()
        val valid = PairingToken.generate(ttl = 2.seconds, timeSource = time)
        val expiring = PairingToken.generate(ttl = 2.seconds, timeSource = time)

        time += 1_999.milliseconds
        assertTrue(valid.verify(valid.qrValue))
        time += 1.milliseconds
        assertFalse(expiring.verify(expiring.qrValue))
    }

    @Test
    fun `default lifetime is five minutes`() {
        val time = TestTimeSource()
        val valid = PairingToken.generate(timeSource = time)
        val expiring = PairingToken.generate(timeSource = time)

        time += 5.minutes - 1.milliseconds
        assertTrue(valid.verify(valid.qrValue))
        time += 1.milliseconds
        assertFalse(expiring.verify(expiring.qrValue))
    }

    @Test
    fun `nonpositive or indefinite lifetimes are rejected`() {
        for (ttl in listOf(Duration.ZERO, (-1).seconds, Duration.INFINITE)) {
            assertFailsWith<IllegalArgumentException> { PairingToken.generate(ttl = ttl) }
        }
    }

    @Test
    fun `racing redemptions produce one success`() {
        val pool = Executors.newFixedThreadPool(4)
        val token = PairingToken.generate(timeSource = TestTimeSource())
        val start = CountDownLatch(1)

        try {
            val attempts = List(8) {
                pool.submit<Boolean> {
                    start.await()
                    token.verify(token.qrValue)
                }
            }
            start.countDown()

            assertEquals(1, attempts.count { it.get(5, TimeUnit.SECONDS) })
        } finally {
            pool.shutdownNow()
        }
    }
}
