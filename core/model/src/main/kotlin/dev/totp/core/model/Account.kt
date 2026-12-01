package dev.totp.core.model

/** A decrypted account, only ever held in memory. */
data class Account(
    val id: String,
    val issuer: String,
    val accountName: String,
    val secret: OtpSecret,
    val parameters: OtpParameters,
    val isPinned: Boolean,
    val createdAtMillis: Long,
) {
    /** Same secret + same label = the same account (used to skip duplicates). */
    fun isSameAs(other: NewAccount): Boolean =
        secret == other.secret &&
            issuer.trim().equals(other.issuer.trim(), ignoreCase = true) &&
            accountName.trim().equals(other.accountName.trim(), ignoreCase = true)
}

/** An account that has been validated but not yet persisted. */
data class NewAccount(
    val issuer: String,
    val accountName: String,
    val secret: OtpSecret,
    val parameters: OtpParameters,
    val isPinned: Boolean = false,
)

object AccountLimits {
    const val MAX_LABEL_LENGTH = 128
}

/**
 * What the vault currently contains. [unreadableCount] > 0 means rows exist that the
 * device key can no longer decrypt (e.g. Keystore reset) — surfaced to the user,
 * never silently dropped.
 */
data class VaultSnapshot(
    val accounts: List<Account>,
    val unreadableCount: Int,
    /** The database itself could not be read (I/O / corruption); [accounts] is empty. */
    val loadFailed: Boolean = false,
)

data class ImportSummary(
    val imported: Int,
    val skippedDuplicates: Int,
    val skippedInvalid: Int,
)
