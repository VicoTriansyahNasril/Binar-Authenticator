package dev.binar.feature.settings.backup

import dev.binar.core.designsystem.component.ErrorText
import dev.binar.core.model.BackupError
import dev.binar.core.model.VaultError
import dev.binar.feature.settings.R

internal fun BackupError.toErrorText(): ErrorText = when (this) {
    BackupError.NotABackupFile -> ErrorText(R.string.err_backup_not_backup_title, R.string.err_backup_not_backup_body)
    is BackupError.UnsupportedVersion -> ErrorText(R.string.err_backup_version_title, R.string.err_backup_version_body)
    BackupError.WrongPasswordOrCorrupted -> ErrorText(R.string.err_backup_password_title, R.string.err_backup_password_body)
    BackupError.InvalidContent -> ErrorText(R.string.err_backup_content_title, R.string.err_backup_content_body)
    BackupError.FileTooLarge -> ErrorText(R.string.err_backup_too_large_title, R.string.err_backup_too_large_body)
    BackupError.EmptyVault -> ErrorText(R.string.err_backup_empty_title, R.string.err_backup_empty_body)
    is BackupError.Io -> ErrorText(R.string.err_backup_io_title, R.string.err_backup_io_body)
    is BackupError.Vault -> when (error) {
        VaultError.KeystoreUnavailable, VaultError.KeyInvalidated, VaultError.EncryptionFailed ->
            ErrorText(R.string.err_backup_keystore_title, R.string.err_backup_keystore_body)
        VaultError.DuplicateAccount, VaultError.NotFound, is VaultError.StorageFailure ->
            ErrorText(R.string.err_backup_io_title, R.string.err_backup_io_body)
    }
}
