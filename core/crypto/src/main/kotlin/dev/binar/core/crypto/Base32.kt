package dev.binar.core.crypto

import dev.binar.core.model.Outcome

sealed interface Base32Error {
    data object Empty : Base32Error

    /** [position] is 0-based within the normalized input (spaces/dashes removed). */
    data class InvalidCharacter(val character: Char, val position: Int) : Base32Error

    /** Length that cannot be produced by any byte sequence (mod 8 ∈ {1, 3, 6}). */
    data object InvalidLength : Base32Error
}

/**
 * RFC 4648 §6 Base32 (alphabet `A–Z2–7`).
 *
 * Decoding is lenient in the ways real-world TOTP secrets need — case-insensitive,
 * ignores spaces/dashes used for readability, padding optional — and strict about
 * everything else: any other character is reported with its position.
 */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val PAD = '='

    private val DECODE_TABLE = IntArray(128) { -1 }.also { table ->
        ALPHABET.forEachIndexed { index, c ->
            table[c.code] = index
            table[c.lowercaseChar().code] = index
        }
    }

    /** Strips readability separators and trailing padding; keeps case for error reporting. */
    fun normalize(input: String): String =
        input.filterNot { it.isWhitespace() || it == '-' }.trimEnd(PAD)

    fun decode(input: String): Outcome<ByteArray, Base32Error> {
        val text = normalize(input)
        if (text.isEmpty()) return Outcome.Failure(Base32Error.Empty)

        text.forEachIndexed { index, c ->
            if (c.code >= 128 || DECODE_TABLE[c.code] < 0) {
                return Outcome.Failure(Base32Error.InvalidCharacter(c, index))
            }
        }
        if (text.length % 8 in INVALID_REMAINDERS) return Outcome.Failure(Base32Error.InvalidLength)

        val out = ByteArray(text.length * 5 / 8)
        var buffer = 0
        var bitsInBuffer = 0
        var outIndex = 0
        for (c in text) {
            buffer = (buffer shl 5) or DECODE_TABLE[c.code]
            bitsInBuffer += 5
            if (bitsInBuffer >= 8) {
                bitsInBuffer -= 8
                out[outIndex++] = (buffer shr bitsInBuffer).toByte()
                buffer = buffer and ((1 shl bitsInBuffer) - 1)
            }
        }
        return Outcome.Success(out)
    }

    /** Encodes with RFC 4648 padding when [padding] is true (otpauth URIs use no padding). */
    fun encode(bytes: ByteArray, padding: Boolean = false): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder((bytes.size + 4) / 5 * 8)
        var buffer = 0
        var bitsInBuffer = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsInBuffer += 8
            while (bitsInBuffer >= 5) {
                bitsInBuffer -= 5
                sb.append(ALPHABET[(buffer shr bitsInBuffer) and 0x1F])
            }
            buffer = buffer and ((1 shl bitsInBuffer) - 1)
        }
        if (bitsInBuffer > 0) sb.append(ALPHABET[(buffer shl (5 - bitsInBuffer)) and 0x1F])
        if (padding) while (sb.length % 8 != 0) sb.append(PAD)
        return sb.toString()
    }

    private val INVALID_REMAINDERS = setOf(1, 3, 6)
}
