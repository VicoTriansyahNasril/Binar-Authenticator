package dev.totp.core.database

import dev.totp.core.database.repository.AccountPayload
import dev.totp.core.database.repository.AccountPayloadCodec
import dev.totp.core.model.OtpAlgorithm
import dev.totp.core.model.OtpParameters
import dev.totp.core.model.OtpSecret
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountPayloadCodecTest {

    private val payload = AccountPayload(
        issuer = "Example Ünïcode",
        accountName = "alice@example.com",
        secret = OtpSecret(ByteArray(20) { it.toByte() }),
        parameters = OtpParameters(OtpAlgorithm.SHA512, digits = 8, periodSeconds = 60),
    )

    @Test
    fun roundTrip_preservesEveryField() {
        val decoded = AccountPayloadCodec.decode(AccountPayloadCodec.encode(payload))!!
        assertEquals(payload.issuer, decoded.issuer)
        assertEquals(payload.accountName, decoded.accountName)
        assertEquals(payload.secret, decoded.secret)
        assertEquals(payload.parameters, decoded.parameters)
    }

    @Test
    fun truncatedPayload_decodesToNull() {
        val bytes = AccountPayloadCodec.encode(payload)
        assertNull(AccountPayloadCodec.decode(bytes.copyOf(bytes.size - 3)))
    }

    @Test
    fun unknownVersion_decodesToNull() {
        val bytes = AccountPayloadCodec.encode(payload).also { it[0] = 42 }
        assertNull(AccountPayloadCodec.decode(bytes))
    }
}
