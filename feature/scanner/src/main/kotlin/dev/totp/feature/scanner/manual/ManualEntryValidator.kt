package dev.totp.feature.scanner.manual

import dev.totp.core.crypto.Base32
import dev.totp.core.crypto.Base32Error
import dev.totp.core.model.AccountLimits
import dev.totp.core.model.NewAccount
import dev.totp.core.model.OtpAlgorithm
import dev.totp.core.model.OtpParameters
import dev.totp.core.model.OtpSecret
import dev.totp.core.model.Outcome

data class ManualEntryForm(
    val issuer: String = "",
    val accountName: String = "",
    val secret: String = "",
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = OtpParameters.DEFAULT_DIGITS,
    val period: String = OtpParameters.DEFAULT_PERIOD_SECONDS.toString(),
)

sealed interface LabelError {
    /** Both issuer and account name are blank: the account would be unidentifiable. */
    data object BothEmpty : LabelError
    data object TooLong : LabelError
}

sealed interface SecretError {
    data object Required : SecretError
    data class InvalidCharacter(val character: Char) : SecretError
    data object InvalidLength : SecretError
    data object TooShort : SecretError
    data object TooLong : SecretError
}

sealed interface PeriodError {
    data object NotANumber : PeriodError
    data object OutOfRange : PeriodError
}

data class FormErrors(
    val issuer: LabelError? = null,
    val accountName: LabelError? = null,
    val secret: SecretError? = null,
    val period: PeriodError? = null,
) {
    val isEmpty: Boolean get() = issuer == null && accountName == null && secret == null && period == null
}

object ManualEntryValidator {

    fun validate(form: ManualEntryForm): Outcome<NewAccount, FormErrors> {
        val issuer = form.issuer.trim()
        val name = form.accountName.trim()

        val bothEmpty = issuer.isEmpty() && name.isEmpty()
        val issuerError = when {
            issuer.length > AccountLimits.MAX_LABEL_LENGTH -> LabelError.TooLong
            else -> null
        }
        val nameError = when {
            bothEmpty -> LabelError.BothEmpty
            name.length > AccountLimits.MAX_LABEL_LENGTH -> LabelError.TooLong
            else -> null
        }

        val periodValue = form.period.trim().toIntOrNull()
        val periodError = when {
            periodValue == null -> PeriodError.NotANumber
            periodValue !in OtpParameters.PERIOD_RANGE_SECONDS -> PeriodError.OutOfRange
            else -> null
        }

        var secretBytes: ByteArray? = null
        val secretError: SecretError? = when (val decoded = Base32.decode(form.secret)) {
            is Outcome.Failure -> when (val e = decoded.error) {
                Base32Error.Empty -> SecretError.Required
                is Base32Error.InvalidCharacter -> SecretError.InvalidCharacter(e.character)
                Base32Error.InvalidLength -> SecretError.InvalidLength
            }
            is Outcome.Success -> {
                secretBytes = decoded.value
                when {
                    decoded.value.size < OtpSecret.MIN_BYTES -> SecretError.TooShort
                    decoded.value.size > OtpSecret.MAX_BYTES -> SecretError.TooLong
                    else -> null
                }
            }
        }

        try {
            val errors = FormErrors(issuerError, nameError, secretError, periodError)
            if (!errors.isEmpty) return Outcome.Failure(errors)
            val parameters = OtpParameters.create(form.algorithm, form.digits, periodValue!!)
                ?: return Outcome.Failure(errors.copy(period = PeriodError.OutOfRange))
            return Outcome.Success(NewAccount(issuer, name, OtpSecret(secretBytes!!), parameters))
        } finally {
            secretBytes?.fill(0)
        }
    }
}
