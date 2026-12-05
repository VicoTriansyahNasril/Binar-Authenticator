package dev.binar.feature.scanner

import dev.binar.core.model.AccountSource
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.Outcome
import dev.binar.feature.scanner.manual.FormErrors
import dev.binar.feature.scanner.manual.LabelError
import dev.binar.feature.scanner.manual.ManualEntryForm
import dev.binar.feature.scanner.manual.ManualEntryValidator
import dev.binar.feature.scanner.manual.ManualField
import dev.binar.feature.scanner.manual.PeriodError
import dev.binar.feature.scanner.manual.SecretError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualEntryValidatorTest {

    private val valid = ManualEntryForm(
        issuer = " GitHub ",
        accountName = "octocat",
        secret = "gezd gnbv gy3t qojq gezd gnbv gy3t qojq",
        algorithm = OtpAlgorithm.SHA512,
        digits = 8,
        period = "60",
    )

    private fun errors(form: ManualEntryForm): FormErrors =
        (ManualEntryValidator.validate(form) as Outcome.Failure).error

    @Test
    fun validForm_producesTrimmedManualAccount() {
        val account = (ManualEntryValidator.validate(valid) as Outcome.Success).value
        assertEquals("GitHub", account.issuer)
        assertEquals(OtpAlgorithm.SHA512, account.parameters.algorithm)
        assertEquals(8, account.parameters.digits)
        assertEquals(60, account.parameters.periodSeconds)
        assertEquals(20, account.secret.size)
        assertEquals(AccountSource.Manual, account.source)
    }

    @Test
    fun requiresIssuerOrAccountName() {
        assertEquals(LabelError.BothEmpty, errors(valid.copy(issuer = " ", accountName = "")).accountName)
        assertEquals(true, ManualEntryValidator.validate(valid.copy(issuer = "")) is Outcome.Success)
    }

    @Test
    fun reportsSecretProblemsPrecisely() {
        assertEquals(SecretError.Required, errors(valid.copy(secret = "")).secret)
        assertEquals(SecretError.Required, errors(valid.copy(secret = " - ")).secret)
        assertEquals(SecretError.InvalidCharacters(listOf('8')), errors(valid.copy(secret = "ABCDEFG8")).secret)
        assertEquals(SecretError.InvalidLength, errors(valid.copy(secret = "ABC")).secret)
        assertEquals(SecretError.TooShort, errors(valid.copy(secret = "JBSWY3DP")).secret)
    }

    @Test
    fun listsEveryDistinctInvalidCharacter_inOrderOfAppearance() {
        assertEquals(
            SecretError.InvalidCharacters(listOf('8', '1')),
            errors(valid.copy(secret = "JBSW Y3DP EHPK 3PX8 1")).secret,
        )
        assertEquals(
            SecretError.InvalidCharacters(listOf('0', '!', 'é')),
            errors(valid.copy(secret = "a0b0!c-dé")).secret,
        )
    }

    @Test
    fun validatesPeriod() {
        assertEquals(PeriodError.NotANumber, errors(valid.copy(period = "")).period)
        assertEquals(PeriodError.OutOfRange, errors(valid.copy(period = "5")).period)
        assertEquals(PeriodError.OutOfRange, errors(valid.copy(period = "301")).period)
    }

    @Test
    fun reportsAllErrorsAtOnce() {
        val e = errors(ManualEntryForm(issuer = "", accountName = "", secret = "!", period = "0"))
        assertEquals(LabelError.BothEmpty, e.accountName)
        assertEquals(SecretError.InvalidCharacters(listOf('!')), e.secret)
        assertEquals(PeriodError.OutOfRange, e.period)
    }

    @Test
    fun visibleErrors_waitForTouchOrSubmit_exceptOnesTypingCannotFix() {
        val form = ManualEntryForm(accountName = "x".repeat(200), secret = "JBSW8", period = "")
        val all = errors(form)

        val untouched = all.visible(form, touched = emptySet(), submitted = false)
        assertEquals(LabelError.TooLong, untouched.accountName)
        assertEquals(SecretError.InvalidCharacters(listOf('8')), untouched.secret)
        assertNull(untouched.period)

        val short = ManualEntryForm(secret = "JBSWY3DP")
        val shortErrors = errors(short)
        val whileTyping = shortErrors.visible(short, touched = emptySet(), submitted = false)
        assertNull(whileTyping.secret)
        assertNull(whileTyping.accountName)

        val leftFields = shortErrors.visible(short, touched = setOf(ManualField.Secret, ManualField.AccountName), submitted = false)
        assertEquals(SecretError.TooShort, leftFields.secret)
        assertEquals(LabelError.BothEmpty, leftFields.accountName)

        assertEquals(all, all.visible(form, touched = emptySet(), submitted = true))
    }
}
