package dev.binar.core.database.repository

import android.database.SQLException
import dev.binar.core.crypto.CipherError
import dev.binar.core.crypto.SealedBox
import dev.binar.core.crypto.SecretCipher
import dev.binar.core.database.di.ApplicationScope
import dev.binar.core.database.di.IoDispatcher
import dev.binar.core.database.room.AccountDao
import dev.binar.core.database.room.AccountEntity
import dev.binar.core.model.Account
import dev.binar.core.model.AccountSource
import dev.binar.core.model.DuplicatePolicy
import dev.binar.core.model.EpochClock
import dev.binar.core.model.NewAccount
import dev.binar.core.model.Outcome
import dev.binar.core.model.VaultError
import dev.binar.core.model.VaultSnapshot
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class VaultAccountRepository @Inject constructor(
    private val dao: AccountDao,
    private val cipher: SecretCipher,
    private val clock: EpochClock,
    @IoDispatcher private val io: CoroutineDispatcher,
    @ApplicationScope scope: CoroutineScope,
) : AccountRepository {

    /**
     * Decrypted accounts keyed by row id. Keystore calls cross a binder boundary, so
     * re-decrypting every row on each emission (e.g. after a pin toggle) is avoided;
     * an entry is reused only while the row's ciphertext is byte-identical.
     */
    private val cache = ConcurrentHashMap<String, CachedAccount>()

    /** Serializes writes so duplicate checks cannot race each other. */
    private val writeMutex = Mutex()

    override val vault: Flow<VaultSnapshot> = dao.observeAll()
        .map(::decryptAll)
        .catch { emit(VaultSnapshot(emptyList(), unreadableCount = 0, loadFailed = true)) }
        .flowOn(io)
        .shareIn(scope, SharingStarted.WhileSubscribed(SHARE_TIMEOUT_MS), replay = 1)

    override suspend fun snapshot(): VaultSnapshot = withContext(io) {
        try {
            decryptAll(dao.getAll())
        } catch (_: SQLException) {
            VaultSnapshot(emptyList(), unreadableCount = 0, loadFailed = true)
        }
    }

    override suspend fun add(account: NewAccount): Outcome<Account, VaultError> = write {
        val existing = decryptAll(dao.getAll()).accounts
        if (existing.any { it.isSameAs(account) }) return@write Outcome.Failure(VaultError.DuplicateAccount)
        val meta = RowMeta(
            createdAt = clock.currentTimeMillis(),
            position = dao.maxPosition() + 1,
            groupId = account.groupId,
            source = account.source,
        )
        when (val sealed = seal(account, UUID.randomUUID().toString(), meta)) {
            is Outcome.Failure -> sealed
            is Outcome.Success -> {
                dao.insert(sealed.value.first)
                Outcome.Success(sealed.value.second)
            }
        }
    }

    override suspend fun addAll(
        accounts: List<NewAccount>,
        duplicates: DuplicatePolicy,
    ): Outcome<AddAllResult, VaultError> = write {
        val known = decryptAll(dao.getAll()).accounts.toMutableList()
        val entities = ArrayList<AccountEntity>(accounts.size)
        var found = 0
        var skipped = 0
        val baseTime = clock.currentTimeMillis()
        var position = dao.maxPosition()
        accounts.forEachIndexed { index, candidate ->
            if (known.any { it.isSameAs(candidate) }) {
                found++
                if (duplicates == DuplicatePolicy.Skip) {
                    skipped++
                    return@forEachIndexed
                }
            }
            // Distinct timestamps + positions keep the backup's original ordering stable.
            val meta = RowMeta(baseTime + index, ++position, candidate.groupId, candidate.source, candidate.isPinned)
            when (val sealed = seal(candidate, UUID.randomUUID().toString(), meta)) {
                is Outcome.Failure -> return@write sealed
                is Outcome.Success -> {
                    entities += sealed.value.first
                    known += sealed.value.second
                }
            }
        }
        dao.insertAll(entities)
        Outcome.Success(AddAllResult(added = entities.size, skippedDuplicates = skipped, duplicatesFound = found))
    }

    override suspend fun delete(id: String): Outcome<Unit, VaultError> = write {
        cache.remove(id)
        if (dao.deleteById(id) > 0) Outcome.Success(Unit) else Outcome.Failure(VaultError.NotFound)
    }

    override suspend fun restore(account: Account): Outcome<Unit, VaultError> = write {
        val payload = NewAccount(account.issuer, account.accountName, account.secret, account.parameters, account.isPinned)
        val meta = RowMeta(
            createdAt = account.createdAtMillis,
            position = account.position,
            groupId = account.groupId,
            source = account.source,
            pinned = account.isPinned,
            copyCount = account.copyCount,
        )
        when (val sealed = seal(payload, account.id, meta)) {
            is Outcome.Failure -> sealed
            is Outcome.Success -> {
                dao.upsert(sealed.value.first)
                Outcome.Success(Unit)
            }
        }
    }

    override suspend fun setPinned(id: String, pinned: Boolean): Outcome<Unit, VaultError> = write {
        if (dao.updatePinned(id, pinned) > 0) Outcome.Success(Unit) else Outcome.Failure(VaultError.NotFound)
    }

    override suspend fun setGroup(id: String, groupId: String?): Outcome<Unit, VaultError> = write {
        if (dao.updateGroup(id, groupId) > 0) Outcome.Success(Unit) else Outcome.Failure(VaultError.NotFound)
    }

    override suspend fun rename(id: String, issuer: String, accountName: String): Outcome<Unit, VaultError> = write {
        val row = dao.getById(id) ?: return@write Outcome.Failure(VaultError.NotFound)
        val current = decryptRow(row) ?: return@write Outcome.Failure(VaultError.KeyInvalidated)
        val payload = NewAccount(issuer, accountName, current.secret, current.parameters)
        val meta = RowMeta(row.createdAtMillis, row.position, row.groupId, current.source, row.isPinned, row.copyCount)
        when (val sealed = seal(payload, id, meta)) {
            is Outcome.Failure -> sealed
            is Outcome.Success -> {
                val entity = sealed.value.first
                if (dao.updateCiphertext(id, entity.iv, entity.ciphertext) > 0) {
                    Outcome.Success(Unit)
                } else {
                    Outcome.Failure(VaultError.NotFound)
                }
            }
        }
    }

    override suspend fun reorder(orderedIds: List<String>): Outcome<Unit, VaultError> = write {
        val listed = orderedIds.toHashSet()
        val rest = dao.getAll().map { it.id }.filterNot { it in listed }
        dao.updatePositions(orderedIds + rest)
        Outcome.Success(Unit)
    }

    override suspend fun recordCopy(id: String) {
        // Best effort: a failed counter update must never get in the way of copying a code.
        write {
            dao.incrementCopyCount(id)
            Outcome.Success(Unit)
        }
    }

    override suspend fun purgeUnreadable(): Outcome<Int, VaultError> = write {
        val unreadable = dao.getAll().filter { decryptRow(it) == null }.map { it.id }
        Outcome.Success(if (unreadable.isEmpty()) 0 else dao.deleteInChunks(unreadable))
    }

    private suspend inline fun <T> write(
        crossinline block: suspend () -> Outcome<T, VaultError>,
    ): Outcome<T, VaultError> = withContext(io) {
        writeMutex.withLock {
            try {
                block()
            } catch (e: SQLException) {
                Outcome.Failure(VaultError.StorageFailure(e))
            } catch (e: IllegalStateException) {
                // Room wraps some I/O failures (e.g. disk full) in IllegalStateException.
                Outcome.Failure(VaultError.StorageFailure(e))
            }
        }
    }

    /** Plaintext row metadata that travels alongside the sealed payload. */
    private class RowMeta(
        val createdAt: Long,
        val position: Long,
        val groupId: String?,
        val source: AccountSource,
        val pinned: Boolean? = null,
        val copyCount: Int = 0,
    )

    private fun seal(account: NewAccount, id: String, meta: RowMeta): Outcome<Pair<AccountEntity, Account>, VaultError> {
        val plaintext = AccountPayloadCodec.encode(
            AccountPayload(account.issuer.trim(), account.accountName.trim(), account.secret, account.parameters),
        )
        val pinned = meta.pinned ?: account.isPinned
        try {
            return when (val result = cipher.encrypt(plaintext, aad(id))) {
                is Outcome.Failure -> Outcome.Failure(result.error.toVaultError())
                is Outcome.Success -> {
                    val box = result.value
                    val entity = AccountEntity(
                        id = id,
                        iv = box.iv,
                        ciphertext = box.ciphertext,
                        isPinned = pinned,
                        createdAtMillis = meta.createdAt,
                        groupId = meta.groupId,
                        position = meta.position,
                        copyCount = meta.copyCount,
                        source = meta.source.name,
                    )
                    val decrypted = Account(
                        id = id,
                        issuer = account.issuer.trim(),
                        accountName = account.accountName.trim(),
                        secret = account.secret,
                        parameters = account.parameters,
                        isPinned = pinned,
                        createdAtMillis = meta.createdAt,
                        groupId = meta.groupId,
                        position = meta.position,
                        copyCount = meta.copyCount,
                        source = meta.source,
                    )
                    cache[id] = CachedAccount(box.ciphertext, decrypted)
                    Outcome.Success(entity to decrypted)
                }
            }
        } finally {
            plaintext.fill(0)
        }
    }

    private fun decryptAll(rows: List<AccountEntity>): VaultSnapshot {
        val accounts = ArrayList<Account>(rows.size)
        var unreadable = 0
        for (row in rows) {
            val account = decryptRow(row)
            if (account == null) unreadable++ else accounts += account
        }
        cache.keys.retainAll(rows.mapTo(HashSet(rows.size)) { it.id })
        return VaultSnapshot(accounts, unreadable)
    }

    private fun decryptRow(row: AccountEntity): Account? {
        cache[row.id]?.takeIf { it.ciphertext.contentEquals(row.ciphertext) }?.let {
            return it.account.withRow(row)
        }
        val plaintext = (cipher.decrypt(SealedBox(row.iv, row.ciphertext), aad(row.id)) as? Outcome.Success)?.value
            ?: return null
        try {
            val payload = AccountPayloadCodec.decode(plaintext) ?: return null
            val account = Account(
                id = row.id,
                issuer = payload.issuer,
                accountName = payload.accountName,
                secret = payload.secret,
                parameters = payload.parameters,
                isPinned = row.isPinned,
                createdAtMillis = row.createdAtMillis,
            ).withRow(row)
            cache[row.id] = CachedAccount(row.ciphertext, account)
            return account
        } finally {
            plaintext.fill(0)
        }
    }

    private class CachedAccount(val ciphertext: ByteArray, val account: Account)

    private companion object {
        const val SHARE_TIMEOUT_MS = 5_000L

        fun aad(id: String): ByteArray = "account:$id".toByteArray(Charsets.UTF_8)

        fun Account.withRow(row: AccountEntity): Account = copy(
            isPinned = row.isPinned,
            createdAtMillis = row.createdAtMillis,
            groupId = row.groupId,
            position = row.position,
            copyCount = row.copyCount,
            source = AccountSource.entries.firstOrNull { it.name == row.source } ?: AccountSource.Unknown,
        )

        fun CipherError.toVaultError(): VaultError = when (this) {
            is CipherError.KeyUnavailable -> VaultError.KeystoreUnavailable
            CipherError.KeyInvalidated -> VaultError.KeyInvalidated
            CipherError.AuthenticationFailed, is CipherError.Failure -> VaultError.EncryptionFailed
        }
    }
}
