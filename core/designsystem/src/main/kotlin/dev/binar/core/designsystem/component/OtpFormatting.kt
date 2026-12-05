package dev.binar.core.designsystem.component

/**
 * Splits a code into two groups for at-a-glance reading: `123 456`, `1234 5678`.
 * Odd lengths put the shorter group first (`123 4567`).
 */
fun groupOtp(code: String): String {
    if (code.length < 6) return code
    val split = code.length / 2
    return code.substring(0, split) + " " + code.substring(split)
}

/** Spoken form for screen readers: each digit separately, e.g. "1 2 3, 4 5 6". */
fun spokenOtp(code: String): String =
    groupOtp(code).split(' ').joinToString(", ") { group -> group.toCharArray().joinToString(" ") }

/** Milliseconds left in the current TOTP step. Uses floorMod so it is correct for any epoch. */
fun remainingMillis(epochMillis: Long, periodSeconds: Int): Long {
    val periodMillis = periodSeconds * 1000L
    return periodMillis - Math.floorMod(epochMillis, periodMillis)
}

/** Seconds shown to the user: counts N..1, never 0 (0 is already the next step). */
fun remainingSeconds(epochMillis: Long, periodSeconds: Int): Int =
    ((remainingMillis(epochMillis, periodSeconds) + 999) / 1000).toInt()

const val EXPIRING_THRESHOLD_MILLIS: Long = 5_000L
