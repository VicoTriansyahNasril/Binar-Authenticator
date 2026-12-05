package dev.binar.core.database.backup

import dev.binar.core.crypto.BackupCryptoError
import dev.binar.core.crypto.PasswordBackupCipher
import dev.binar.core.database.di.DefaultDispatcher
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.database.repository.GroupRepository
import dev.binar.core.model.BackupError
import dev.binar.core.model.DuplicatePolicy
import dev.binar.core.model.EpochClock
import dev.binar.core.model.ImportSummary
import dev.binar.core.model.Outcome
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** A sealed backup plus how many accounts it holds (for the "last backup" line). */
class ExportedBackup(val bytes: ByteArray, val accountCount: Int)

interface BackupRepository {
    /** Produces the encrypted backup file contents. */
    suspend fun export(password: CharArray): Outcome<ExportedBackup, BackupError>

    suspend fun import(
        data: ByteArray,
        password: CharArray,
        duplicates: DuplicatePolicy = DuplicatePolicy.Skip,
    ): Outcome<ImportSummary, BackupError>

    companion object {
        const val MIN_PASSWORD_LENGTH = 12

        /** A vault of thousands of accounts is still far below this. */
        const val MAX_FILE_BYTES = 5 * 1024 * 1024

        const val FILE_EXTENSION = "otpbak"
    }
}

internal class EncryptedBackupRepository @Inject constructor(
    private val accounts: AccountRepository,
    private val groups: GroupRepository,
    private val cipher: PasswordBackupCipher,
    private val clock: EpochClock,
    @DefaultDispatcher private val cpu: CoroutineDispatcher,
) : BackupRepository {

    override suspend fun export(password: CharArray): Outcome<ExportedBackup, BackupError> {
        val snapshot = accounts.snapshot()
        if (snapshot.loadFailed) return Outcome.Failure(BackupError.Io(null))
        if (snapshot.accounts.isEmpty()) return Outcome.Failure(BackupError.EmptyVault)
        val groupNames = groups.groups.first().associate { it.id to it.name }
        return withContext(cpu) {
            val ordered = snapshot.accounts.sortedWith(compareBy({ it.position }, { it.createdAtMillis }))
            val plaintext = BackupCodec.encode(ordered, groupNames, clock.currentTimeMillis())
            try {
                Outcome.Success(ExportedBackup(cipher.seal(plaintext, password), ordered.size))
            } finally {
                plaintext.fill(0)
            }
        }
    }

    override suspend fun import(
        data: ByteArray,
        password: CharArray,
        duplicates: DuplicatePolicy,
    ): Outcome<ImportSummary, BackupError> {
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

        // Group labels are matched by name, so importing twice never duplicates a group.
        val groupIds = HashMap<String, String?>()
        val withGroups = decoded.accounts.mapIndexed { index, account ->
            val label = decoded.groups[index] ?: return@mapIndexed account
            val id = groupIds.getOrPut(label.lowercase()) { (groups.findOrCreate(label) as? Outcome.Success)?.value?.id }
            account.copy(groupId = id)
        }

        return when (val added = accounts.addAll(withGroups, duplicates)) {
            is Outcome.Failure -> Outcome.Failure(BackupError.Vault(added.error))
            is Outcome.Success -> Outcome.Success(
                ImportSummary(
                    imported = added.value.added,
                    skippedDuplicates = added.value.skippedDuplicates,
                    skippedInvalid = decoded.invalidEntries,
                    duplicatesFound = added.value.duplicatesFound,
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
