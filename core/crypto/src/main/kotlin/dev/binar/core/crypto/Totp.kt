package dev.binar.core.crypto

import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.core.model.OtpSecret
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** A generated code and the time window it is valid for. */
data class TotpCode(
    val code: String,
    val counter: Long,
    val validFromMillis: Long,
    val validUntilMillis: Long,
)

/**
 * HOTP (RFC 4226) and TOTP (RFC 6238). Pure and thread-safe: no Android types,
 * no shared mutable state, so it can be verified with the official test vectors.
 */
object Totp {
    /** T0 in RFC 6238 §4.1. */
    private const val T0_SECONDS = 0L

    private val POWERS_OF_TEN = IntArray(10).also { p ->
        p[0] = 1
        for (i in 1 until p.size) p[i] = p[i - 1] * 10
    }

    /** RFC 6238 §4.2: T = floor((unixTime − T0) / X). Floor (not truncation) for pre-1970 times. */
    fun counterAt(epochMillis: Long, periodSeconds: Int): Long {
        require(periodSeconds > 0) { "period must be positive" }
        val seconds = Math.floorDiv(epochMillis, 1000L)
        return Math.floorDiv(seconds - T0_SECONDS, periodSeconds.toLong())
    }

    fun generate(secret: OtpSecret, parameters: OtpParameters, epochMillis: Long): TotpCode {
        val counter = counterAt(epochMillis, parameters.periodSeconds)
        val periodMillis = parameters.periodSeconds * 1000L
        val from = (counter * parameters.periodSeconds + T0_SECONDS) * 1000L
        val key = secret.copyBytes()
        try {
            val code = hotp(key, counter, parameters.algorithm, parameters.digits)
            return TotpCode(code, counter, from, from + periodMillis)
        } finally {
            key.fill(0)
        }
    }

    /** RFC 4226 §5.3: HMAC → dynamic truncation → modulo 10^digits, left-padded with zeros. */
    fun hotp(key: ByteArray, counter: Long, algorithm: OtpAlgorithm, digits: Int): String {
        require(digits in 1..9) { "digits must be in 1..9" }
        val message = ByteArray(8)
        var value = counter
        for (i in 7 downTo 0) {
            message[i] = (value and 0xFF).toByte()
            value = value ushr 8
        }

        val mac = Mac.getInstance(algorithm.jcaName)
        mac.init(SecretKeySpec(key, algorithm.jcaName))
        val hash = mac.doFinal(message)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        hash.fill(0)

        val otp = binary % POWERS_OF_TEN[digits]
        return otp.toString().padStart(digits, '0')
    }

    private val OtpAlgorithm.jcaName: String
        get() = when (this) {
            OtpAlgorithm.SHA1 -> "HmacSHA1"
            OtpAlgorithm.SHA256 -> "HmacSHA256"
            OtpAlgorithm.SHA512 -> "HmacSHA512"
        }
}
