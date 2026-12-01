package dev.totp.core.database.backup

import dev.totp.core.crypto.BackupCryptoError
import dev.totp.core.crypto.PasswordBackupCipher
import dev.totp.core.database.di.DefaultDispatcher
import dev.totp.core.database.repository.AccountRepository
import dev.totp.core.model.BackupError
import dev.totp.core.model.EpochClock
import dev.totp.core.model.ImportSummary
import dev.totp.core.model.Outcome
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

interface BackupRepository {
    /** Produces the encrypted backup file contents. */
    suspend fun export(password: CharArray): Outcome<ByteArray, BackupError>

    suspend fun import(data: ByteArray, password: CharArray): Outcome<ImportSummary, BackupError>

    companion object {
        const val MIN_PASSWORD_LENGTH = 8

        /** A vault of thousands of accounts is still far below this. */
        const val MAX_FILE_BYTES = 5 * 1024 * 1024
    }
}

internal class EncryptedBackupRepository @Inject constructor(
    private val accounts: AccountRepository,
    private val cipher: PasswordBackupCipher,
    private val clock: EpochClock,
    @DefaultDispatcher private val cpu: CoroutineDispatcher,
) : BackupRepository {

    override suspend fun export(password: CharArray): Outcome<ByteArray, BackupError> {
        val snapshot = accounts.snapshot()
        if (snapshot.loadFailed) return Outcome.Failure(BackupError.Io(null))
        if (snapshot.accounts.isEmpty()) return Outcome.Failure(BackupError.EmptyVault)
        return withContext(cpu) {
            val plaintext = BackupCodec.encode(snapshot.accounts, clock.currentTimeMillis())
            try {
                Outcome.Success(cipher.seal(plaintext, password))
            } finally {
                plaintext.fill(0)
            }
        }
    }

    override suspend fun import(data: ByteArray, password: CharArray): Outcome<ImportSummary, BackupError> {
        if (data.size > BackupRepository.MAX_FILE_BYTES) return Outcome.Failure(BackupError.FileTooLarge)

        val plaintext = when (val opened = withContext(cpu) { cipher.open(data, password) }) {
            is Outcome.Failure -> return Outcome.Failure(opened.error.toBackupError())
            is Outcome.Success -> opened.value
        }
        val decoded = try {
            when (val result = BackupCodec.decode(plaintext)) {
                is Outcome.Failure -> return Outcome.Failure(BackupError.InvalidContent)
                is Outcome.Success -> result.value
            }
        } finally {
            plaintext.fill(0)
        }

        return when (val added = accounts.addAll(decoded.accounts)) {
            is Outcome.Failure -> Outcome.Failure(BackupError.Vault(added.error))
            is Outcome.Success -> Outcome.Success(
                ImportSummary(
                    imported = added.value.added,
                    skippedDuplicates = added.value.skippedDuplicates,
                    skippedInvalid = decoded.invalidEntries,
                ),
            )
        }
    }

    private fun BackupCryptoError.toBackupError(): BackupError = when (this) {
        BackupCryptoError.NotABackup -> BackupError.NotABackupFile
        is BackupCryptoError.UnsupportedVersion -> BackupError.UnsupportedVersion(version)
        BackupCryptoError.WrongPasswordOrCorrupted -> BackupError.WrongPasswordOrCorrupted
        BackupCryptoError.Malformed -> BackupError.WrongPasswordOrCorrupted
    }
}
