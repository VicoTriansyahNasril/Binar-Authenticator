package dev.totp.feature.scanner

import androidx.annotation.StringRes
import dev.totp.core.model.VaultError
import dev.totp.feature.scanner.parser.OtpAuthParseError

@StringRes
internal fun OtpAuthParseError.messageRes(): Int = when (this) {
    OtpAuthParseError.NotOtpAuth -> R.string.scan_error_not_otpauth
    OtpAuthParseError.MigrationFormatUnsupported -> R.string.scan_error_migration
    OtpAuthParseError.HotpUnsupported -> R.string.scan_error_hotp
    OtpAuthParseError.UnknownType -> R.string.scan_error_unknown_type
    OtpAuthParseError.MissingLabel -> R.string.scan_error_missing_label
    OtpAuthParseError.LabelTooLong -> R.string.scan_error_label_too_long
    OtpAuthParseError.MissingSecret -> R.string.scan_error_missing_secret
    is OtpAuthParseError.InvalidSecret -> R.string.scan_error_invalid_secret
    OtpAuthParseError.SecretTooShort -> R.string.scan_error_secret_short
    OtpAuthParseError.SecretTooLong -> R.string.scan_error_secret_long
    OtpAuthParseError.UnsupportedAlgorithm -> R.string.scan_error_algorithm
    OtpAuthParseError.UnsupportedDigits -> R.string.scan_error_digits
    OtpAuthParseError.UnsupportedPeriod -> R.string.scan_error_period
    OtpAuthParseError.Malformed -> R.string.scan_error_malformed
}

@StringRes
internal fun VaultError.messageRes(): Int = when (this) {
    VaultError.DuplicateAccount -> R.string.add_error_duplicate
    VaultError.KeystoreUnavailable, VaultError.KeyInvalidated, VaultError.EncryptionFailed -> R.string.add_error_keystore
    is VaultError.StorageFailure -> R.string.add_error_storage
    VaultError.NotFound -> R.string.add_error_generic
}
