package dev.binar.core.database.repository

import dev.binar.core.model.Account
import dev.binar.core.model.DuplicatePolicy
import dev.binar.core.model.NewAccount
import dev.binar.core.model.Outcome
import dev.binar.core.model.VaultError
import dev.binar.core.model.VaultSnapshot
import kotlinx.coroutines.flow.Flow

data class AddAllResult(val added: Int, val skippedDuplicates: Int, val duplicatesFound: Int = skippedDuplicates)

interface AccountRepository {
    /** Decrypted view of the vault; re-emits on every change. Never throws. */
    val vault: Flow<VaultSnapshot>

    /** Decrypts every row again, so rows that failed before are retried. */
    suspend fun snapshot(): VaultSnapshot

    suspend fun add(account: NewAccount): Outcome<Account, VaultError>

    /**
     * Adds [accounts] in order, after everything already in the vault. Entries that already
     * exist (same secret + label) are skipped or kept according to [duplicates].
     */
    suspend fun addAll(
        accounts: List<NewAccount>,
        duplicates: DuplicatePolicy = DuplicatePolicy.Skip,
    ): Outcome<AddAllResult, VaultError>

    suspend fun delete(id: String): Outcome<Unit, VaultError>

    /** Re-inserts a previously deleted account with its original id and metadata (undo). */
    suspend fun restore(account: Account): Outcome<Unit, VaultError>

    suspend fun setPinned(id: String, pinned: Boolean): Outcome<Unit, VaultError>

    suspend fun setGroup(id: String, groupId: String?): Outcome<Unit, VaultError>

    /** Re-encrypts the account with a new issuer / account name; the secret is unchanged. */
    suspend fun rename(id: String, issuer: String, accountName: String): Outcome<Unit, VaultError>

    /** Stores [orderedIds] as the manual order. Ids not listed keep their relative order after them. */
    suspend fun reorder(orderedIds: List<String>): Outcome<Unit, VaultError>

    suspend fun recordCopy(id: String)

    /** Removes rows the device key can no longer decrypt. Returns how many were removed. */
    suspend fun purgeUnreadable(): Outcome<Int, VaultError>
}
