package dev.totp.core.database.repository

import android.database.SQLException
import dev.totp.core.crypto.CipherError
import dev.totp.core.crypto.SealedBox
import dev.totp.core.crypto.SecretCipher
import dev.totp.core.database.di.ApplicationScope
import dev.totp.core.database.di.IoDispatcher
import dev.totp.core.database.room.AccountDao
import dev.totp.core.database.room.AccountEntity
import dev.totp.core.model.Account
import dev.totp.core.model.EpochClock
import dev.totp.core.model.NewAccount
import dev.totp.core.model.Outcome
import dev.totp.core.model.VaultError
import dev.totp.core.model.VaultSnapshot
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

    override suspend fun snapshot(): VaultSnapshot = withContext(io) { decryptAll(dao.getAll()) }

    override suspend fun add(account: NewAccount): Outcome<Account, VaultError> = write {
        val existing = decryptAll(dao.getAll()).accounts
        if (existing.any { it.isSameAs(account) }) return@write Outcome.Failure(VaultError.DuplicateAccount)
        when (val sealed = seal(account, UUID.randomUUID().toString(), clock.currentTimeMillis())) {
            is Outcome.Failure -> sealed
            is Outcome.Success -> {
                dao.insert(sealed.value.first)
                Outcome.Success(sealed.value.second)
            }
        }
    }

    override suspend fun addAll(accounts: List<NewAccount>): Outcome<AddAllResult, VaultError> = write {
        val known = decryptAll(dao.getAll()).accounts.toMutableList()
        val entities = ArrayList<AccountEntity>(accounts.size)
        var duplicates = 0
        val baseTime = clock.currentTimeMillis()
        accounts.forEachIndexed { index, candidate ->
            if (known.any { it.isSameAs(candidate) }) {
                duplicates++
                return@forEachIndexed
            }
            // Distinct timestamps keep the backup's original ordering stable.
            when (val sealed = seal(candidate, UUID.randomUUID().toString(), baseTime + index)) {
                is Outcome.Failure -> return@write sealed
                is Outcome.Success -> {
                    entities += sealed.value.first
                    known += sealed.value.second
                }
            }
        }
        dao.insertAll(entities)
        Outcome.Success(AddAllResult(added = entities.size, skippedDuplicates = duplicates))
    }

    override suspend fun delete(id: String): Outcome<Unit, VaultError> = write {
        cache.remove(id)
        if (dao.deleteById(id) > 0) Outcome.Success(Unit) else Outcome.Failure(VaultError.NotFound)
    }

    override suspend fun restore(account: Account): Outcome<Unit, VaultError> = write {
        val payload = NewAccount(account.issuer, account.accountName, account.secret, account.parameters, account.isPinned)
        when (val sealed = seal(payload, account.id, account.createdAtMillis)) {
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

    private fun seal(account: NewAccount, id: String, createdAt: Long): Outcome<Pair<AccountEntity, Account>, VaultError> {
        val plaintext = AccountPayloadCodec.encode(
            AccountPayload(account.issuer.trim(), account.accountName.trim(), account.secret, account.parameters),
        )
        try {
            return when (val result = cipher.encrypt(plaintext, aad(id))) {
                is Outcome.Failure -> Outcome.Failure(result.error.toVaultError())
                is Outcome.Success -> {
                    val box = result.value
                    val entity = AccountEntity(id, box.iv, box.ciphertext, account.isPinned, createdAt)
                    val decrypted = Account(
                        id = id,
                        issuer = account.issuer.trim(),
                        accountName = account.accountName.trim(),
                        secret = account.secret,
                        parameters = account.parameters,
                        isPinned = account.isPinned,
                        createdAtMillis = createdAt,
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
            return it.account.copy(isPinned = row.isPinned, createdAtMillis = row.createdAtMillis)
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
            )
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

        fun CipherError.toVaultError(): VaultError = when (this) {
            is CipherError.KeyUnavailable -> VaultError.KeystoreUnavailable
            CipherError.KeyInvalidated -> VaultError.KeyInvalidated
            CipherError.AuthenticationFailed, is CipherError.Failure -> VaultError.EncryptionFailed
        }
    }
}
