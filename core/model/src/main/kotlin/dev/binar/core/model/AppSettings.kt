package dev.binar.core.model

data class AppSettings(
    val appLockEnabled: Boolean = false,
    val lockTimeout: LockTimeout = LockTimeout.SECONDS_30,
    val clipboardTimeout: ClipboardTimeout = ClipboardTimeout.SECONDS_30,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** FLAG_SECURE: keep codes out of screenshots, recordings and the Recents thumbnail. */
    val blockScreenshots: Boolean = true,
    /** Codes stay masked until the card is tapped. */
    val hideCodes: Boolean = false,
    val sortOrder: SortOrder = SortOrder.MANUAL,
    /** "Semua" view is split into one section per group. */
    val groupSections: Boolean = true,
    /** Pinned accounts get their own section above the rest. */
    val pinnedOnTop: Boolean = true,
    /** The first-run welcome screen has been completed. */
    val onboardingDone: Boolean = false,
    val lastBackup: BackupStamp? = null,
)

data class BackupStamp(val atMillis: Long, val accountCount: Int)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class SortOrder { MANUAL, ISSUER_AZ, MOST_COPIED, NEWEST }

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
