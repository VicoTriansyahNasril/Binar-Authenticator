package dev.totp.core.database.repository

import dev.totp.core.model.Account
import dev.totp.core.model.NewAccount
import dev.totp.core.model.Outcome
import dev.totp.core.model.VaultError
import dev.totp.core.model.VaultSnapshot
import kotlinx.coroutines.flow.Flow

data class AddAllResult(val added: Int, val skippedDuplicates: Int)

interface AccountRepository {
    /** Decrypted view of the vault; re-emits on every change. Never throws. */
    val vault: Flow<VaultSnapshot>

    suspend fun snapshot(): VaultSnapshot

    suspend fun add(account: NewAccount): Outcome<Account, VaultError>

    /** Adds every account that is not already present (same secret + label). */
    suspend fun addAll(accounts: List<NewAccount>): Outcome<AddAllResult, VaultError>

    suspend fun delete(id: String): Outcome<Unit, VaultError>

    /** Re-inserts a previously deleted account with its original id and timestamp (undo). */
    suspend fun restore(account: Account): Outcome<Unit, VaultError>

    suspend fun setPinned(id: String, pinned: Boolean): Outcome<Unit, VaultError>

    /** Removes rows the device key can no longer decrypt. Returns how many were removed. */
    suspend fun purgeUnreadable(): Outcome<Int, VaultError>
}
