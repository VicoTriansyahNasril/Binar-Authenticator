package dev.binar.core.model

/** A decrypted account, only ever held in memory. */
data class Account(
    val id: String,
    val issuer: String,
    val accountName: String,
    val secret: OtpSecret,
    val parameters: OtpParameters,
    val isPinned: Boolean,
    val createdAtMillis: Long,
    /** Local label only; null = "Tanpa grup". */
    val groupId: String? = null,
    /** Manual sort position (ascending). Ties fall back to [createdAtMillis]. */
    val position: Long = 0L,
    /** How often a code was copied; counted on-device for the "most copied" sort. */
    val copyCount: Int = 0,
    val source: AccountSource = AccountSource.Unknown,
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
    val groupId: String? = null,
    val source: AccountSource = AccountSource.Unknown,
)

/** How an account got into the vault, shown on the edit screen. */
enum class AccountSource { Unknown, QrCode, Manual, Backup }

/** A user-defined label for organising accounts. Plaintext: it holds no secret material. */
data class AccountGroup(
    val id: String,
    val name: String,
    val position: Long,
)

object GroupLimits {
    const val MAX_NAME_LENGTH = 32
}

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
    /** Entries that already existed on the device (kept or skipped per [DuplicatePolicy]). */
    val duplicatesFound: Int = skippedDuplicates,
)

/** What an import does with entries that already exist on the device. */
enum class DuplicatePolicy { Skip, KeepBoth }
