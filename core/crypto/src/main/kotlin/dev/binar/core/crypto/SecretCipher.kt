package dev.binar.core.crypto

import dev.binar.core.model.Outcome

/** Ciphertext + the nonce it was sealed with. The GCM tag is appended to [ciphertext]. */
class SealedBox(val iv: ByteArray, val ciphertext: ByteArray)

sealed interface CipherError {
    data class KeyUnavailable(val cause: Throwable?) : CipherError
    data object KeyInvalidated : CipherError

    /** GCM tag mismatch: wrong key, tampered data, or mismatched associated data. */
    data object AuthenticationFailed : CipherError
    data class Failure(val cause: Throwable?) : CipherError
}

/**
 * Authenticated encryption with a device-bound key.
 * [associatedData] is authenticated but not encrypted; use it to bind a ciphertext
 * to its row so blobs cannot be swapped between records.
 */
interface SecretCipher {
    fun encrypt(plaintext: ByteArray, associatedData: ByteArray): Outcome<SealedBox, CipherError>
    fun decrypt(box: SealedBox, associatedData: ByteArray): Outcome<ByteArray, CipherError>
}
