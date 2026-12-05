package dev.binar.feature.scanner

import dev.binar.core.designsystem.component.ErrorText
import dev.binar.core.model.VaultError
import dev.binar.feature.scanner.parser.OtpAuthParseError

internal fun OtpAuthParseError.toErrorText(): ErrorText = when (this) {
    OtpAuthParseError.NotOtpAuth -> ErrorText(R.string.err_not_otpauth_title, R.string.err_not_otpauth_body)
    OtpAuthParseError.MigrationFormatUnsupported -> ErrorText(R.string.err_migration_title, R.string.err_migration_body)
    OtpAuthParseError.HotpUnsupported -> ErrorText(R.string.err_hotp_title, R.string.err_hotp_body)
    OtpAuthParseError.UnknownType -> ErrorText(R.string.err_unknown_type_title, R.string.err_unknown_type_body)
    OtpAuthParseError.MissingLabel -> ErrorText(R.string.err_missing_label_title, R.string.err_qr_incomplete_body)
    OtpAuthParseError.LabelTooLong -> ErrorText(R.string.err_label_too_long_title, R.string.err_qr_manual_body)
    OtpAuthParseError.MissingSecret -> ErrorText(R.string.err_missing_secret_title, R.string.err_qr_incomplete_body)
    is OtpAuthParseError.InvalidSecret -> ErrorText(R.string.err_invalid_secret_title, R.string.err_qr_damaged_body)
    OtpAuthParseError.SecretTooShort -> ErrorText(R.string.err_secret_short_title, R.string.err_secret_short_body)
    OtpAuthParseError.SecretTooLong -> ErrorText(R.string.err_secret_long_title, R.string.err_qr_damaged_body)
    OtpAuthParseError.UnsupportedAlgorithm -> ErrorText(R.string.err_algorithm_title, R.string.err_algorithm_body)
    OtpAuthParseError.UnsupportedDigits -> ErrorText(R.string.err_digits_title, R.string.err_digits_body)
    OtpAuthParseError.UnsupportedPeriod -> ErrorText(R.string.err_period_title, R.string.err_period_body)
    OtpAuthParseError.Malformed -> ErrorText(R.string.err_malformed_title, R.string.err_qr_damaged_body)
}

internal fun VaultError.toErrorText(): ErrorText = when (this) {
    VaultError.DuplicateAccount -> ErrorText(R.string.err_duplicate_title, R.string.err_duplicate_body)
    VaultError.KeystoreUnavailable, VaultError.EncryptionFailed ->
        ErrorText(R.string.err_keystore_title, R.string.err_keystore_body)
    VaultError.KeyInvalidated -> ErrorText(R.string.err_key_invalidated_title, R.string.err_key_invalidated_body)
    is VaultError.StorageFailure -> ErrorText(R.string.err_storage_title, R.string.err_storage_body)
    VaultError.NotFound -> ErrorText(R.string.err_generic_title, R.string.err_generic_body)
}
