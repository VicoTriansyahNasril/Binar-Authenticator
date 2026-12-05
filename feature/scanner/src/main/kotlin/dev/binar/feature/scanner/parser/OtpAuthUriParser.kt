package dev.binar.feature.scanner.parser

import dev.binar.core.crypto.Base32
import dev.binar.core.crypto.Base32Error
import dev.binar.core.model.AccountLimits
import dev.binar.core.model.AccountSource
import dev.binar.core.model.NewAccount
import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.core.model.OtpSecret
import dev.binar.core.model.Outcome
import java.io.UnsupportedEncodingException
import java.net.URLDecoder

sealed interface OtpAuthParseError {
    /** Any QR code that is not an otpauth URI (a URL, Wi-Fi config, plain text…). */
    data object NotOtpAuth : OtpAuthParseError

    /** Google Authenticator bulk export (`otpauth-migration://`). */
    data object MigrationFormatUnsupported : OtpAuthParseError

    data object HotpUnsupported : OtpAuthParseError
    data object UnknownType : OtpAuthParseError
    data object MissingLabel : OtpAuthParseError
    data object LabelTooLong : OtpAuthParseError
    data object MissingSecret : OtpAuthParseError
    data class InvalidSecret(val error: Base32Error) : OtpAuthParseError
    data object SecretTooShort : OtpAuthParseError
    data object SecretTooLong : OtpAuthParseError
    data object UnsupportedAlgorithm : OtpAuthParseError
    data object UnsupportedDigits : OtpAuthParseError
    data object UnsupportedPeriod : OtpAuthParseError
    data object Malformed : OtpAuthParseError
}

/**
 * Parser for the Key URI Format used by authenticator QR codes:
 * `otpauth://totp/Issuer:account?secret=BASE32&issuer=Issuer&algorithm=SHA1&digits=6&period=30`
 *
 * Pure Kotlin (no android.net.Uri) so it is unit-testable on the JVM and behaves the
 * same on every API level. Every rejection is a typed error, never an exception.
 */
object OtpAuthUriParser {
    private const val SCHEME = "otpauth://"
    private const val MIGRATION_SCHEME = "otpauth-migration://"
    private const val MAX_URI_LENGTH = 4096

    fun parse(raw: String): Outcome<NewAccount, OtpAuthParseError> {
        val input = raw.trim()
        if (input.startsWith(MIGRATION_SCHEME, ignoreCase = true)) return fail(OtpAuthParseError.MigrationFormatUnsupported)
        if (!input.startsWith(SCHEME, ignoreCase = true)) return fail(OtpAuthParseError.NotOtpAuth)
        if (input.length > MAX_URI_LENGTH) return fail(OtpAuthParseError.Malformed)

        val rest = input.substring(SCHEME.length).substringBefore('#')
        val type = rest.substringBefore('/', missingDelimiterValue = "")
        when (type.lowercase()) {
            "totp" -> Unit
            "hotp" -> return fail(OtpAuthParseError.HotpUnsupported)
            "" -> return fail(OtpAuthParseError.Malformed)
            else -> return fail(OtpAuthParseError.UnknownType)
        }

        val afterType = rest.substringAfter('/')
        val rawLabel = afterType.substringBefore('?')
        val rawQuery = afterType.substringAfter('?', missingDelimiterValue = "")

        val label = decodePath(rawLabel) ?: return fail(OtpAuthParseError.Malformed)
        val params = parseQuery(rawQuery) ?: return fail(OtpAuthParseError.Malformed)

        val labelIssuer = if (label.contains(':')) label.substringBefore(':').trim() else ""
        val accountName = (if (label.contains(':')) label.substringAfter(':') else label).trim()
        // The `issuer` parameter is authoritative; the label prefix is the legacy fallback.
        val issuer = params["issuer"]?.trim()?.takeIf { it.isNotEmpty() } ?: labelIssuer

        if (issuer.isEmpty() && accountName.isEmpty()) return fail(OtpAuthParseError.MissingLabel)
        if (issuer.length > AccountLimits.MAX_LABEL_LENGTH || accountName.length > AccountLimits.MAX_LABEL_LENGTH) {
            return fail(OtpAuthParseError.LabelTooLong)
        }

        val secretText = params["secret"]?.takeIf { it.isNotBlank() } ?: return fail(OtpAuthParseError.MissingSecret)
        val secretBytes = when (val decoded = Base32.decode(secretText)) {
            is Outcome.Failure -> return fail(OtpAuthParseError.InvalidSecret(decoded.error))
            is Outcome.Success -> decoded.value
        }

        try {
            if (secretBytes.size < OtpSecret.MIN_BYTES) return fail(OtpAuthParseError.SecretTooShort)
            if (secretBytes.size > OtpSecret.MAX_BYTES) return fail(OtpAuthParseError.SecretTooLong)

            val algorithm = params["algorithm"]
                ?.let { OtpAlgorithm.fromUriName(it) ?: return fail(OtpAuthParseError.UnsupportedAlgorithm) }
                ?: OtpAlgorithm.SHA1
            val digits = params["digits"]
                ?.let { it.trim().toIntOrNull() ?: return fail(OtpAuthParseError.UnsupportedDigits) }
                ?: OtpParameters.DEFAULT_DIGITS
            if (digits !in OtpParameters.SUPPORTED_DIGITS) return fail(OtpAuthParseError.UnsupportedDigits)
            val period = params["period"]
                ?.let { it.trim().toIntOrNull() ?: return fail(OtpAuthParseError.UnsupportedPeriod) }
                ?: OtpParameters.DEFAULT_PERIOD_SECONDS
            if (period !in OtpParameters.PERIOD_RANGE_SECONDS) return fail(OtpAuthParseError.UnsupportedPeriod)

            return Outcome.Success(
                NewAccount(
                    issuer = issuer,
                    accountName = accountName,
                    secret = OtpSecret(secretBytes),
                    parameters = OtpParameters(algorithm, digits, period),
                    source = AccountSource.QrCode,
                ),
            )
        } finally {
            secretBytes.fill(0)
        }
    }

    /** Path segments use RFC 3986 percent-encoding only: a literal '+' stays '+'. */
    private fun decodePath(value: String): String? = decode(value.replace("+", "%2B"))

    /** Lower-cased keys; first occurrence wins; query values use form encoding ('+' = space). */
    private fun parseQuery(query: String): Map<String, String>? {
        if (query.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val key = decode(pair.substringBefore('='))?.lowercase() ?: return null
            val value = decode(pair.substringAfter('=', missingDelimiterValue = "")) ?: return null
            result.putIfAbsent(key, value)
        }
        return result
    }

    private fun decode(value: String): String? = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: UnsupportedEncodingException) {
        null
    }

    private fun fail(error: OtpAuthParseError): Outcome<NewAccount, OtpAuthParseError> = Outcome.Failure(error)
}
