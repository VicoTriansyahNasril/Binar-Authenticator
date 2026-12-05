package dev.binar.feature.scanner

import dev.binar.core.crypto.Base32
import dev.binar.core.crypto.Base32Error
import dev.binar.core.model.AccountSource
import dev.binar.core.model.NewAccount
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpSecret
import dev.binar.core.model.Outcome
import dev.binar.feature.scanner.parser.OtpAuthParseError
import dev.binar.feature.scanner.parser.OtpAuthUriParser
import org.junit.Assert.assertEquals
import org.junit.Test

class OtpAuthUriParserTest {

    /**
     * Base32 of the public RFC 6238 test seed "12345678901234567890". Built at runtime so
     * secret scanners don't mistake a published test vector for a leaked key.
     */
    private val secret = Base32.encode("12345678901234567890".toByteArray())

    private fun ok(uri: String): NewAccount = (OtpAuthUriParser.parse(uri) as Outcome.Success).value
    private fun err(uri: String): OtpAuthParseError = (OtpAuthUriParser.parse(uri) as Outcome.Failure).error

    @Test
    fun parsesFullUri() {
        val account = ok("otpauth://totp/ACME%20Co:john.doe@email.com?secret=$secret&issuer=ACME%20Co&algorithm=SHA256&digits=8&period=60")
        assertEquals("ACME Co", account.issuer)
        assertEquals("john.doe@email.com", account.accountName)
        assertEquals(OtpSecret("12345678901234567890".toByteArray()), account.secret)
        assertEquals(OtpAlgorithm.SHA256, account.parameters.algorithm)
        assertEquals(8, account.parameters.digits)
        assertEquals(60, account.parameters.periodSeconds)
        assertEquals(AccountSource.QrCode, account.source)
    }

    @Test
    fun appliesDefaults_whenParametersMissing() {
        val account = ok("otpauth://totp/alice?secret=$secret")
        assertEquals("", account.issuer)
        assertEquals("alice", account.accountName)
        assertEquals(OtpAlgorithm.SHA1, account.parameters.algorithm)
        assertEquals(6, account.parameters.digits)
        assertEquals(30, account.parameters.periodSeconds)
    }

    @Test
    fun issuerParameter_winsOverLabelPrefix_andSchemeIsCaseInsensitive() {
        val account = ok("OTPAUTH://TOTP/Old:bob?SECRET=${secret.lowercase()}&Issuer=New")
        assertEquals("New", account.issuer)
        assertEquals("bob", account.accountName)
    }

    @Test
    fun labelPrefix_usedWhenNoIssuerParameter_andPlusIsLiteralInPath() {
        val account = ok("otpauth://totp/Big+Corp:%20carol?secret=$secret")
        assertEquals("Big+Corp", account.issuer)
        assertEquals("carol", account.accountName)
    }

    @Test
    fun rejectsNonOtpauthContent() {
        assertEquals(OtpAuthParseError.NotOtpAuth, err("https://example.com"))
        assertEquals(OtpAuthParseError.NotOtpAuth, err("WIFI:S:home;T:WPA;P:pw;;"))
    }

    @Test
    fun rejectsUnsupportedTypesAndFormats() {
        assertEquals(OtpAuthParseError.HotpUnsupported, err("otpauth://hotp/x?secret=$secret&counter=1"))
        assertEquals(OtpAuthParseError.UnknownType, err("otpauth://steam/x?secret=$secret"))
        assertEquals(OtpAuthParseError.MigrationFormatUnsupported, err("otpauth-migration://offline?data=abc"))
        assertEquals(OtpAuthParseError.Malformed, err("otpauth://"))
    }

    @Test
    fun rejectsBadSecrets() {
        assertEquals(OtpAuthParseError.MissingSecret, err("otpauth://totp/x?issuer=y"))
        assertEquals(OtpAuthParseError.MissingSecret, err("otpauth://totp/x?secret="))
        assertEquals(
            OtpAuthParseError.InvalidSecret(Base32Error.InvalidCharacter('1', 0)),
            err("otpauth://totp/x?secret=1BCDEFGH"),
        )
        assertEquals(OtpAuthParseError.SecretTooShort, err("otpauth://totp/x?secret=JBSWY3DP"))
    }

    @Test
    fun rejectsUnsupportedParameters() {
        assertEquals(OtpAuthParseError.UnsupportedAlgorithm, err("otpauth://totp/x?secret=$secret&algorithm=MD5"))
        assertEquals(OtpAuthParseError.UnsupportedDigits, err("otpauth://totp/x?secret=$secret&digits=7"))
        assertEquals(OtpAuthParseError.UnsupportedDigits, err("otpauth://totp/x?secret=$secret&digits=six"))
        assertEquals(OtpAuthParseError.UnsupportedPeriod, err("otpauth://totp/x?secret=$secret&period=0"))
        assertEquals(OtpAuthParseError.UnsupportedPeriod, err("otpauth://totp/x?secret=$secret&period=99999"))
    }

    @Test
    fun rejectsMissingOrOversizedLabel_andBrokenEncoding() {
        assertEquals(OtpAuthParseError.MissingLabel, err("otpauth://totp/?secret=$secret"))
        assertEquals(OtpAuthParseError.LabelTooLong, err("otpauth://totp/${"a".repeat(200)}?secret=$secret"))
        assertEquals(OtpAuthParseError.Malformed, err("otpauth://totp/bad%zzlabel?secret=$secret"))
    }
}
