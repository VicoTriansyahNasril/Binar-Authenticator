package dev.binar.core.crypto

import dev.binar.core.model.Outcome
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class Base32Test {

    /** RFC 4648 §10 test vectors. */
    private val rfcVectors = listOf(
        "f" to "MY======",
        "fo" to "MZXQ====",
        "foo" to "MZXW6===",
        "foob" to "MZXW6YQ=",
        "fooba" to "MZXW6YTB",
        "foobar" to "MZXW6YTBOI======",
    )

    @Test
    fun encode_matchesRfc4648() {
        rfcVectors.forEach { (plain, encoded) ->
            assertEquals(encoded, Base32.encode(plain.toByteArray(), padding = true))
        }
    }

    @Test
    fun decode_matchesRfc4648_withAndWithoutPadding() {
        rfcVectors.forEach { (plain, encoded) ->
            assertArrayEquals(plain.toByteArray(), decodeOk(encoded))
            assertArrayEquals(plain.toByteArray(), decodeOk(encoded.trimEnd('=')))
        }
    }

    @Test
    fun decode_isCaseInsensitive_andIgnoresSpacesAndDashes() {
        assertArrayEquals("foobar".toByteArray(), decodeOk("mzxw 6ytb-oi"))
    }

    @Test
    fun decode_roundTripsArbitraryBytes() {
        val bytes = ByteArray(64) { (it * 37 + 11).toByte() }
        assertArrayEquals(bytes, decodeOk(Base32.encode(bytes)))
    }

    @Test
    fun decode_rejectsEmpty() {
        assertEquals(Outcome.Failure(Base32Error.Empty), Base32.decode("  = "))
    }

    @Test
    fun decode_reportsInvalidCharacterAndPosition() {
        // '1', '8', '0' are excluded from the alphabet to avoid confusion with I, B, O.
        assertEquals(Outcome.Failure(Base32Error.InvalidCharacter('1', 3)), Base32.decode("ABC1EFGH"))
        assertEquals(Outcome.Failure(Base32Error.InvalidCharacter('é', 0)), Base32.decode("éBCD"))
    }

    @Test
    fun decode_rejectsImpossibleLengths() {
        listOf("A", "ABC", "ABCDEF").forEach {
            assertEquals(it, Outcome.Failure(Base32Error.InvalidLength), Base32.decode(it))
        }
    }

    private fun decodeOk(input: String): ByteArray =
        (Base32.decode(input) as Outcome.Success).value
}
