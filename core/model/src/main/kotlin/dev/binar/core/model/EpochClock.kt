package dev.binar.core.model

/**
 * Wall-clock source. TOTP is defined against Unix time (UTC), so this must be the
 * real wall clock, not a monotonic one. Abstracted so tests can pin time.
 */
fun interface EpochClock {
    fun currentTimeMillis(): Long

    companion object {
        val System: EpochClock = EpochClock { java.lang.System.currentTimeMillis() }
    }
}
