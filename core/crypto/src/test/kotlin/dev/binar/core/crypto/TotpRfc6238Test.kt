package dev.binar.core.crypto

import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.core.model.OtpSecret
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Official test vectors from RFC 6238 Appendix B (8 digits, 30 s step, T0 = 0).
 * The RFC uses a different ASCII seed per hash so the key matches the HMAC output size.
 */
class TotpRfc6238Test {

    private val seedSha1 = "12345678901234567890".toByteArray(Charsets.US_ASCII)
    private val seedSha256 = "12345678901234567890123456789012".toByteArray(Charsets.US_ASCII)
    private val seedSha512 =
        "1234567890123456789012345678901234567890123456789012345678901234".toByteArray(Charsets.US_ASCII)

    private data class Vector(val unixSeconds: Long, val counterHex: String, val sha1: String, val sha256: String, val sha512: String)

    private val vectors = listOf(
        Vector(59L, "0000000000000001", "94287082", "46119246", "90693936"),
        Vector(1111111109L, "00000000023523EC", "07081804", "68084774", "25091201"),
        Vector(1111111111L, "00000000023523ED", "14050471", "67062674", "99943326"),
        Vector(1234567890L, "000000000273EF07", "89005924", "91819424", "93441116"),
        Vector(2000000000L, "0000000003F940AA", "69279037", "90698825", "38618901"),
        Vector(20000000000L, "0000000027BC86AA", "65353130", "77737706", "47863826"),
    )

    @Test
    fun counter_matchesRfcTable() {
        vectors.forEach { v ->
            assertEquals("T at ${v.unixSeconds}", v.counterHex.toLong(16), Totp.counterAt(v.unixSeconds * 1000, 30))
        }
    }

    @Test
    fun sha1_matchesRfcVectors() = assertAll(OtpAlgorithm.SHA1, seedSha1) { it.sha1 }

    @Test
    fun sha256_matchesRfcVectors() = assertAll(OtpAlgorithm.SHA256, seedSha256) { it.sha256 }

    @Test
    fun sha512_matchesRfcVectors() = assertAll(OtpAlgorithm.SHA512, seedSha512) { it.sha512 }

    @Test
    fun sixDigitCode_isLastSixDigitsOfRfcValue() {
        // Same truncated integer, smaller modulus: 6-digit code = 8-digit code mod 10^6.
        val secret = OtpSecret(seedSha1)
        val code = Totp.generate(secret, OtpParameters(OtpAlgorithm.SHA1, 6, 30), 59_000L)
        assertEquals("287082", code.code)
    }

    @Test
    fun validityWindow_coversCurrentStep() {
        val code = Totp.generate(OtpSecret(seedSha1), OtpParameters(OtpAlgorithm.SHA1, 8, 30), 59_000L)
        assertEquals(30_000L, code.validFromMillis)
        assertEquals(60_000L, code.validUntilMillis)
    }

    @Test
    fun boundary_codeChangesExactlyAtStepEdge() {
        val secret = OtpSecret(seedSha1)
        val params = OtpParameters(OtpAlgorithm.SHA1, 8, 30)
        val lastMsOfStep = Totp.generate(secret, params, 59_999L)
        val firstMsOfNext = Totp.generate(secret, params, 60_000L)
        assertEquals(1L, lastMsOfStep.counter)
        assertEquals(2L, firstMsOfNext.counter)
    }

    @Test
    fun counter_usesFloorForNegativeTime() {
        assertEquals(-1L, Totp.counterAt(-1L, 30))
    }

    private fun assertAll(algorithm: OtpAlgorithm, seed: ByteArray, expected: (Vector) -> String) {
        val secret = OtpSecret(seed)
        val params = OtpParameters(algorithm, digits = 8, periodSeconds = 30)
        vectors.forEach { v ->
            val actual = Totp.generate(secret, params, v.unixSeconds * 1000).code
            assertEquals("$algorithm at T=${v.unixSeconds}", expected(v), actual)
        }
    }
}
