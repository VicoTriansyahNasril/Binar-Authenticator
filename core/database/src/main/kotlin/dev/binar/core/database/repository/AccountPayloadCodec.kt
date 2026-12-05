package dev.binar.core.database.repository

import dev.binar.core.model.OtpAlgorithm
import dev.binar.core.model.OtpParameters
import dev.binar.core.model.OtpSecret
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/** The plaintext that gets sealed into [dev.binar.core.database.room.AccountEntity.ciphertext]. */
internal class AccountPayload(
    val issuer: String,
    val accountName: String,
    val secret: OtpSecret,
    val parameters: OtpParameters,
)

/**
 * Compact versioned binary encoding. Binary (not JSON) so the secret never becomes an
 * immutable String on the heap; the byte buffers are wiped after use.
 */
internal object AccountPayloadCodec {
    private const val VERSION: Int = 1

    fun encode(payload: AccountPayload): ByteArray {
        val secret = payload.secret.copyBytes()
        val bytes = ByteArrayOutputStream(64 + secret.size)
        try {
            DataOutputStream(bytes).use { out ->
                out.writeByte(VERSION)
                out.writeUTF(payload.issuer)
                out.writeUTF(payload.accountName)
                out.writeUTF(payload.parameters.algorithm.uriName)
                out.writeByte(payload.parameters.digits)
                out.writeShort(payload.parameters.periodSeconds)
                out.writeShort(secret.size)
                out.write(secret)
            }
            return bytes.toByteArray()
        } finally {
            secret.fill(0)
        }
    }

    /** Returns null for anything that is not a well-formed payload of a known version. */
    fun decode(bytes: ByteArray): AccountPayload? = try {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            if (input.readUnsignedByte() != VERSION) return null
            val issuer = input.readUTF()
            val accountName = input.readUTF()
            val algorithm = OtpAlgorithm.fromUriName(input.readUTF()) ?: return null
            val digits = input.readUnsignedByte()
            val period = input.readUnsignedShort()
            val secretSize = input.readUnsignedShort()
            if (secretSize !in OtpSecret.MIN_BYTES..OtpSecret.MAX_BYTES) return null
            val secretBytes = ByteArray(secretSize)
            input.readFully(secretBytes)
            val parameters = OtpParameters.create(algorithm, digits, period)
            val secret = OtpSecret(secretBytes)
            secretBytes.fill(0)
            parameters?.let { AccountPayload(issuer, accountName, secret, it) }
        }
    } catch (_: IOException) {
        null
    }
}
