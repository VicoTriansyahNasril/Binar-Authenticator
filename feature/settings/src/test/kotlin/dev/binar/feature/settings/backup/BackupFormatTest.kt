package dev.binar.feature.settings.backup

import dev.binar.core.model.ImportSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BackupFormatTest {

    @Test
    fun `strength is empty, weak below the minimum, then grows with length and variety`() {
        assertEquals(0, BackupFormat.strengthLevel(""))
        assertEquals(1, BackupFormat.strengthLevel("abc"))
        assertEquals(1, BackupFormat.strengthLevel("Abcdefgh1!x")) // 11 chars: below minimum
        assertEquals(2, BackupFormat.strengthLevel("abcdefghijkl"))
        assertEquals(3, BackupFormat.strengthLevel("abcdefgh123!"))
        assertEquals(3, BackupFormat.strengthLevel("abcdefghijklmnopqrst"))
        assertEquals(4, BackupFormat.strengthLevel("Abcdefghij12345!"))
        assertEquals(4, BackupFormat.strengthLevel("a".repeat(32)))
    }

    @Test
    fun `design example password is strong, not very strong`() {
        assertEquals(3, BackupFormat.strengthLevel("gunung-kopi-senja-41"))
    }

    @Test
    fun `size estimate rounds to whole KB with a 1 KB floor`() {
        assertEquals(1, BackupFormat.estimatedSizeKb(0))
        assertEquals(1, BackupFormat.estimatedSizeKb(1))
        assertEquals(2, BackupFormat.estimatedSizeKb(7)) // 120 + 7 * 230 = 1730 B
        assertEquals(23, BackupFormat.estimatedSizeKb(100))
    }

    @Test
    fun `file size uses the Indonesian decimal comma`() {
        assertEquals("512 B", BackupFormat.fileSize(512))
        assertEquals("2,1 KB", BackupFormat.fileSize(2150))
        assertEquals("1,0 KB", BackupFormat.fileSize(1024))
        assertEquals("1,5 MB", BackupFormat.fileSize(1_572_864))
    }

    @Test
    fun `export file name carries the ISO date and the otpbak extension`() {
        assertEquals("binar-2026-11-14.otpbak", BackupFormat.exportFileName(LocalDate.of(2026, 11, 14)))
    }

    @Test
    fun `backup date is day, short Indonesian month, year`() {
        val millis = LocalDate.of(2026, 11, 14).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals("14 Nov 2026", BackupFormat.backupDate(millis, ZoneOffset.UTC))
    }

    @Test
    fun `iteration count is grouped with dots`() {
        assertEquals("600.000", BackupFormat.groupedNumber(600_000))
    }

    @Test
    fun `new accounts exclude duplicates kept alongside originals`() {
        // Skip: 5 new added, 2 duplicates skipped.
        assertEquals(5, BackupFormat.newAccounts(ImportSummary(imported = 5, skippedDuplicates = 2, skippedInvalid = 0, duplicatesFound = 2)))
        // KeepBoth: 7 added, of which 2 were duplicates.
        assertEquals(5, BackupFormat.newAccounts(ImportSummary(imported = 7, skippedDuplicates = 0, skippedInvalid = 0, duplicatesFound = 2)))
    }
}
