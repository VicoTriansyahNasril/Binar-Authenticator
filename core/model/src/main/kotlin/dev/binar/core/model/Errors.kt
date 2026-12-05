package dev.binar.core.model

/** Failures of the encrypted account store. */
sealed interface VaultError {
    /** Android Keystore could not provide / create the vault key. */
    data object KeystoreUnavailable : VaultError

    /** The vault key was invalidated by the OS (e.g. lock screen removed on some OEMs). */
    data object KeyInvalidated : VaultError

    data object EncryptionFailed : VaultError
    data object DuplicateAccount : VaultError
    data object NotFound : VaultError
    data class StorageFailure(val cause: Throwable?) : VaultError
}

/** Failures of encrypted backup export / import. */
sealed interface BackupError {
    data object NotABackupFile : BackupError
    data class UnsupportedVersion(val version: Int) : BackupError
    data object WrongPasswordOrCorrupted : BackupError
    data object InvalidContent : BackupError
    data object FileTooLarge : BackupError
    data object EmptyVault : BackupError
    data class Io(val cause: Throwable?) : BackupError
    data class Vault(val error: VaultError) : BackupError
}
