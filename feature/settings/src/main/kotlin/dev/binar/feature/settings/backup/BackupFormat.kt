package dev.binar.feature.settings.backup

import dev.binar.core.database.backup.BackupRepository
import dev.binar.core.model.ImportSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Pure helpers behind the backup screens, kept free of Android types so they are unit-tested. */
internal object BackupFormat {

    val Indonesian: Locale = Locale.forLanguageTag("id-ID")

    /** Rough sealed-file size: fixed header + JSON/GCM overhead per account. */
    fun estimatedSizeKb(accountCount: Int): Int =
        ((HEADER_BYTES + PER_ACCOUNT_BYTES * accountCount) / 1024.0).roundToInt().coerceAtLeast(1)

    /** "512 B", "2,1 KB", "1,4 MB" — Indonesian decimal comma. */
    fun fileSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Indonesian, "%.1f KB", bytes / 1024.0)
        else -> String.format(Indonesian, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    /** "binar-2026-11-14.otpbak" */
    fun exportFileName(date: LocalDate): String = "binar-$date.${BackupRepository.FILE_EXTENSION}"

    /** "14 Nov 2026" */
    fun backupDate(atMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofPattern("d MMM yyyy", Indonesian).format(Instant.ofEpochMilli(atMillis).atZone(zone))

    /** "600.000" */
    fun groupedNumber(value: Int): String = String.format(Indonesian, "%,d", value)

    /**
     * Strength level for the four-segment meter: 0 empty, 1 weak (below the minimum),
     * 2 fair, 3 strong, 4 very strong. Length dominates; character variety helps.
     */
    fun strengthLevel(password: CharSequence): Int {
        val length = password.length
        if (length == 0) return 0
        if (length < BackupRepository.MIN_PASSWORD_LENGTH) return 1
        val classes = characterClasses(password)
        return when {
            (length >= 24 && classes >= 3) || (length >= 16 && classes >= 4) || length >= 32 -> 4
            (length >= 16 && classes >= 2) || (length >= 12 && classes >= 3) || length >= 20 -> 3
            else -> 2
        }
    }

    private fun characterClasses(password: CharSequence): Int {
        var lower = false
        var upper = false
        var digit = false
        var other = false
        password.forEach { ch ->
            when {
                ch.isLowerCase() -> lower = true
                ch.isUpperCase() -> upper = true
                ch.isDigit() -> digit = true
                else -> other = true
            }
        }
        return listOf(lower, upper, digit, other).count { it }
    }

    /** Accounts that were not on the device before (duplicates kept via KeepBoth are not "new"). */
    fun newAccounts(summary: ImportSummary): Int =
        (summary.imported - (summary.duplicatesFound - summary.skippedDuplicates)).coerceAtLeast(0)

    private const val HEADER_BYTES = 120
    private const val PER_ACCOUNT_BYTES = 230
}
