package dev.binar.core.model

/**
 * TOTP generation parameters. Construction is validated; use [create] when the
 * input is untrusted (QR, manual entry, backup file) to get `null` instead of an exception.
 */
data class OtpParameters(
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = DEFAULT_DIGITS,
    val periodSeconds: Int = DEFAULT_PERIOD_SECONDS,
) {
    init {
        require(digits in SUPPORTED_DIGITS) { "Unsupported digits: $digits" }
        require(periodSeconds in PERIOD_RANGE_SECONDS) { "Unsupported period: $periodSeconds" }
    }

    companion object {
        const val DEFAULT_DIGITS = 6
        const val DEFAULT_PERIOD_SECONDS = 30
        val SUPPORTED_DIGITS: Set<Int> = setOf(6, 8)
        val PERIOD_RANGE_SECONDS: IntRange = 10..300

        fun create(algorithm: OtpAlgorithm, digits: Int, periodSeconds: Int): OtpParameters? =
            if (digits in SUPPORTED_DIGITS && periodSeconds in PERIOD_RANGE_SECONDS) {
                OtpParameters(algorithm, digits, periodSeconds)
            } else {
                null
            }
    }
}
