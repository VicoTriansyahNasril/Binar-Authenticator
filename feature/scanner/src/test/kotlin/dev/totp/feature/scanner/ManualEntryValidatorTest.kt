package dev.totp.feature.scanner

import dev.totp.core.model.OtpAlgorithm
import dev.totp.core.model.Outcome
import dev.totp.feature.scanner.manual.FormErrors
import dev.totp.feature.scanner.manual.LabelError
import dev.totp.feature.scanner.manual.ManualEntryForm
import dev.totp.feature.scanner.manual.ManualEntryValidator
import dev.totp.feature.scanner.manual.PeriodError
import dev.totp.feature.scanner.manual.SecretError
import org.junit.Assert.assertEquals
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
    fun validForm_producesTrimmedAccount() {
        val account = (ManualEntryValidator.validate(valid) as Outcome.Success).value
        assertEquals("GitHub", account.issuer)
        assertEquals(OtpAlgorithm.SHA512, account.parameters.algorithm)
        assertEquals(8, account.parameters.digits)
        assertEquals(60, account.parameters.periodSeconds)
        assertEquals(20, account.secret.size)
    }

    @Test
    fun requiresIssuerOrAccountName() {
        assertEquals(LabelError.BothEmpty, errors(valid.copy(issuer = " ", accountName = "")).accountName)
        assertEquals(true, ManualEntryValidator.validate(valid.copy(issuer = "")) is Outcome.Success)
    }

    @Test
    fun reportsSecretProblemsPrecisely() {
        assertEquals(SecretError.Required, errors(valid.copy(secret = "")).secret)
        assertEquals(SecretError.InvalidCharacter('8'), errors(valid.copy(secret = "ABCDEFG8")).secret)
        assertEquals(SecretError.InvalidLength, errors(valid.copy(secret = "ABC")).secret)
        assertEquals(SecretError.TooShort, errors(valid.copy(secret = "JBSWY3DP")).secret)
    }

    @Test
    fun validatesPeriod() {
        assertEquals(PeriodError.NotANumber, errors(valid.copy(period = "")).period)
        assertEquals(PeriodError.OutOfRange, errors(valid.copy(period = "5")).period)
    }

    @Test
    fun reportsAllErrorsAtOnce() {
        val e = errors(ManualEntryForm(issuer = "", accountName = "", secret = "!", period = "0"))
        assertEquals(LabelError.BothEmpty, e.accountName)
        assertEquals(SecretError.InvalidCharacter('!'), e.secret)
        assertEquals(PeriodError.OutOfRange, e.period)
    }
}
