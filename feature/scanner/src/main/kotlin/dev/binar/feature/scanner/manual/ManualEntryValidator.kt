package dev.binar.feature.scanner.manual

import dev.binar.core.crypto.Base32
import dev.binar.core.crypto.Base32Error
import dev.binar.core.model.AccountLimits
import dev.binar.core.model.AccountSource
import dev.binar.core.model.NewAccount
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.core.model.OtpSecret
import dev.binar.core.model.Outcome

data class ManualEntryForm(
    val issuer: String = "",
    val accountName: String = "",
    val secret: String = "",
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = OtpParameters.DEFAULT_DIGITS,
    val period: String = OtpParameters.DEFAULT_PERIOD_SECONDS.toString(),
)

/** Text fields whose errors wait until the user has left them (or tried to save). */
enum class ManualField { Issuer, AccountName, Secret, Period }

sealed interface LabelError {
    /** Both issuer and account name are blank: the account would be unidentifiable. */
    data object BothEmpty : LabelError
    data object TooLong : LabelError
}

sealed interface SecretError {
    data object Required : SecretError

    /** Every distinct non-Base32 character, in the order it first appears. */
    data class InvalidCharacters(val characters: List<Char>) : SecretError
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

    /**
     * The subset shown while the user is still typing:
     * - "too long" and invalid Base32 characters appear immediately (they never fix
     *   themselves by typing more);
     * - "required", "too short" and range problems wait until the field was left once
     *   ([touched]) or a save was attempted ([submitted]).
     */
    fun visible(form: ManualEntryForm, touched: Set<ManualField>, submitted: Boolean): FormErrors {
        fun shown(field: ManualField) = submitted || field in touched
        return FormErrors(
            issuer = issuer.takeIf { it == LabelError.TooLong || shown(ManualField.Issuer) },
            accountName = accountName.takeIf { it == LabelError.TooLong || shown(ManualField.AccountName) },
            secret = secret.takeIf {
                (it is SecretError.InvalidCharacters && form.secret.isNotBlank()) || shown(ManualField.Secret)
            },
            period = period.takeIf { shown(ManualField.Period) },
        )
    }
}

object ManualEntryValidator {

    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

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
        val invalid = invalidCharacters(form.secret)
        val secretError: SecretError? = if (invalid.isNotEmpty()) {
            SecretError.InvalidCharacters(invalid)
        } else {
            when (val decoded = Base32.decode(form.secret)) {
                is Outcome.Failure -> when (val e = decoded.error) {
                    Base32Error.Empty -> SecretError.Required
                    is Base32Error.InvalidCharacter -> SecretError.InvalidCharacters(listOf(e.character))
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
        }

        try {
            val errors = FormErrors(issuerError, nameError, secretError, periodError)
            if (!errors.isEmpty) return Outcome.Failure(errors)
            val parameters = OtpParameters.create(form.algorithm, form.digits, periodValue!!)
                ?: return Outcome.Failure(errors.copy(period = PeriodError.OutOfRange))
            return Outcome.Success(
                NewAccount(
                    issuer = issuer,
                    accountName = name,
                    secret = OtpSecret(secretBytes!!),
                    parameters = parameters,
                    source = AccountSource.Manual,
                ),
            )
        } finally {
            secretBytes?.fill(0)
        }
    }

    /** Separators (spaces, dashes) and trailing padding are ignored, like [Base32.decode] does. */
    private fun invalidCharacters(secret: String): List<Char> =
        Base32.normalize(secret)
            .filter { it.uppercaseChar() !in BASE32_ALPHABET || it.code >= 128 }
            .toList()
            .distinct()
}
