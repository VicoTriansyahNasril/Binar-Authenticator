package dev.binar.core.crypto

import dev.binar.core.model.Outcome
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed interface BackupCryptoError {
    data object NotABackup : BackupCryptoError
    data class UnsupportedVersion(val version: Int) : BackupCryptoError
    data object WrongPasswordOrCorrupted : BackupCryptoError
    data object Malformed : BackupCryptoError
}

/**
 * Portable, password-protected container for backups. Pure JVM (no Keystore) so a backup
 * can be opened on any device with the password.
 *
 * Layout (big-endian):
 * ```
 * magic "TOTPBAK" (7) | version (1) | pbkdf2 iterations (4) | salt (16) | iv (12) | AES-256-GCM ciphertext+tag
 * ```
 * The whole header is GCM associated data, so changing the iteration count, salt or
 * version is detected as tampering instead of silently producing garbage.
 */
class PasswordBackupCipher(
    private val iterations: Int = DEFAULT_ITERATIONS,
    private val random: SecureRandom = SecureRandom(),
) {
    init {
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "iterations out of range" }
    }

    fun seal(plaintext: ByteArray, password: CharArray): ByteArray {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = header(VERSION, iterations, salt, iv)

        val key = deriveKey(password, salt, iterations)
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(header)
            val ciphertext = cipher.doFinal(plaintext)
            return header + ciphertext
        } finally {
            key.fill(0)
        }
    }

    fun open(data: ByteArray, password: CharArray): Outcome<ByteArray, BackupCryptoError> {
        if (data.size < MAGIC.size + 1 || !data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            return Outcome.Failure(BackupCryptoError.NotABackup)
        }
        val version = data[MAGIC.size].toInt() and 0xFF
        if (version != VERSION) return Outcome.Failure(BackupCryptoError.UnsupportedVersion(version))
        if (data.size < HEADER_BYTES + TAG_BITS / 8) return Outcome.Failure(BackupCryptoError.Malformed)

        val buffer = ByteBuffer.wrap(data, MAGIC.size + 1, HEADER_BYTES - MAGIC.size - 1)
        val fileIterations = buffer.int
        // Bounded so a crafted file cannot make us spin for minutes.
        if (fileIterations !in MIN_ITERATIONS..MAX_ITERATIONS) return Outcome.Failure(BackupCryptoError.Malformed)
        val salt = ByteArray(SALT_BYTES).also(buffer::get)
        val iv = ByteArray(IV_BYTES).also(buffer::get)

        val key = deriveKey(password, salt, fileIterations)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(data, 0, HEADER_BYTES)
            Outcome.Success(cipher.doFinal(data, HEADER_BYTES, data.size - HEADER_BYTES))
        } catch (_: AEADBadTagException) {
            Outcome.Failure(BackupCryptoError.WrongPasswordOrCorrupted)
        } catch (_: GeneralSecurityException) {
            Outcome.Failure(BackupCryptoError.Malformed)
        } finally {
            key.fill(0)
        }
    }

    private fun header(version: Int, iterations: Int, salt: ByteArray, iv: ByteArray): ByteArray =
        ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC)
            .put(version.toByte())
            .putInt(iterations)
            .put(salt)
            .put(iv)
            .array()

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance(KDF).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        /** OWASP-recommended order of magnitude for PBKDF2-HMAC-SHA256, tuned for phones. */
        const val DEFAULT_ITERATIONS = 600_000
        const val MIN_ITERATIONS = 1_000
        const val MAX_ITERATIONS = 5_000_000

        private val MAGIC = "TOTPBAK".toByteArray(Charsets.US_ASCII)
        private const val VERSION = 1
        private const val SALT_BYTES = 16
        private const val IV_BYTES = 12
        private const val KEY_BITS = 256
        private const val TAG_BITS = 128
        private const val KDF = "PBKDF2WithHmacSHA256"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private val HEADER_BYTES = MAGIC.size + 1 + 4 + SALT_BYTES + IV_BYTES
    }
}
