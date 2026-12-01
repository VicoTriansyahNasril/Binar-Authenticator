package dev.totp.core.model

data class AppSettings(
    val appLockEnabled: Boolean = false,
    val lockTimeout: LockTimeout = LockTimeout.SECONDS_30,
    val clipboardTimeout: ClipboardTimeout = ClipboardTimeout.SECONDS_30,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Material You colours from the wallpaper (Android 12+) instead of the app palette. */
    val dynamicColor: Boolean = false,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How long the app may stay in the background before the app lock re-engages. */
enum class LockTimeout(val millis: Long) {
    IMMEDIATELY(0L),
    SECONDS_30(30_000L),
    MINUTE_1(60_000L),
    MINUTES_5(300_000L),
}

/** How long a copied code stays on the clipboard. */
enum class ClipboardTimeout(val millis: Long) {
    SECONDS_15(15_000L),
    SECONDS_30(30_000L),
    SECONDS_60(60_000L),
}
