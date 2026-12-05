package dev.binar.core.crypto

import dev.binar.core.model.Outcome
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PasswordBackupCipherTest {

    // Low iteration count keeps the test fast; the format stores the count per file.
    private val cipher = PasswordBackupCipher(iterations = 1_000)
    private val plaintext = "{\"accounts\":[]}".toByteArray()

    @Test
    fun roundTrip_withCorrectPassword() {
        val sealed = cipher.seal(plaintext, "correct horse".toCharArray())
        val opened = cipher.open(sealed, "correct horse".toCharArray())
        assertArrayEquals(plaintext, (opened as Outcome.Success).value)
    }

    @Test
    fun ciphertext_doesNotContainPlaintext() {
        val sealed = cipher.seal(plaintext, "pw-123456".toCharArray())
        assertFalse(String(sealed, Charsets.ISO_8859_1).contains("accounts"))
    }

    @Test
    fun wrongPassword_isDetected() {
        val sealed = cipher.seal(plaintext, "right-password".toCharArray())
        assertEquals(
            Outcome.Failure(BackupCryptoError.WrongPasswordOrCorrupted),
            cipher.open(sealed, "wrong-password".toCharArray()),
        )
    }

    @Test
    fun tamperedHeader_isDetected() {
        val sealed = cipher.seal(plaintext, "pw-123456".toCharArray())
        sealed[20] = (sealed[20].toInt() xor 0x01).toByte() // inside the salt
        assertEquals(
            Outcome.Failure(BackupCryptoError.WrongPasswordOrCorrupted),
            cipher.open(sealed, "pw-123456".toCharArray()),
        )
    }

    @Test
    fun foreignFile_isRejected() {
        assertEquals(
            Outcome.Failure(BackupCryptoError.NotABackup),
            cipher.open("PK\u0003\u0004 zip file".toByteArray(), "x".toCharArray()),
        )
    }

    @Test
    fun futureVersion_isReported() {
        val sealed = cipher.seal(plaintext, "pw".toCharArray())
        sealed[7] = 9
        assertEquals(
            Outcome.Failure(BackupCryptoError.UnsupportedVersion(9)),
            cipher.open(sealed, "pw".toCharArray()),
        )
    }

    @Test
    fun truncatedFile_isMalformed() {
        val sealed = cipher.seal(plaintext, "pw".toCharArray())
        assertEquals(
            Outcome.Failure(BackupCryptoError.Malformed),
            cipher.open(sealed.copyOf(30), "pw".toCharArray()),
        )
    }
}
