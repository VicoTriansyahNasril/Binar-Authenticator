package dev.binar.core.crypto

import dev.binar.core.model.OtpAlgorithm
import org.junit.Assert.assertEquals
import org.junit.Test

/** RFC 4226 Appendix D: HOTP values for the ASCII secret "12345678901234567890". */
class HotpRfc4226Test {

    private val secret = "12345678901234567890".toByteArray(Charsets.US_ASCII)

    private val expected = listOf(
        "755224", "287082", "359152", "969429", "338314",
        "254676", "287922", "162583", "399871", "520489",
    )

    @Test
    fun hotp_matchesAppendixD() {
        expected.forEachIndexed { counter, code ->
            assertEquals("counter $counter", code, Totp.hotp(secret, counter.toLong(), OtpAlgorithm.SHA1, 6))
        }
    }
}
