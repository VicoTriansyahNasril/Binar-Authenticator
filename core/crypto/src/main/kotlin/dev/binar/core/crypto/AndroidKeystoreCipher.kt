package dev.binar.core.crypto

import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.KeyGenParameterSpec
import dev.binar.core.model.Outcome
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AES-256-GCM with a non-exportable key held by Android Keystore (TEE / StrongBox
 * where the OEM provides it). Key material never enters app memory.
 *
 * The key is intentionally *not* user-authentication-bound: the optional app lock is a
 * UI gate, and binding the key would make the vault unreadable whenever the user changes
 * their biometrics. Encryption at rest protects against file extraction; the key cannot
 * leave the device, and `allowBackup=false` keeps the database out of cloud backups.
 */
@Singleton
class AndroidKeystoreCipher @Inject constructor() : SecretCipher {

    private val lock = Any()

    @Volatile
    private var cachedKey: SecretKey? = null

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): Outcome<SealedBox, CipherError> {
        val first = encryptOnce(plaintext, associatedData)
        if (first is Outcome.Failure && first.error == CipherError.KeyInvalidated) {
            // Nothing encrypted with the invalidated key can be recovered anyway; rotate so
            // new data is protected instead of failing forever.
            deleteKey()
            return encryptOnce(plaintext, associatedData)
        }
        return first
    }

    override fun decrypt(box: SealedBox, associatedData: ByteArray): Outcome<ByteArray, CipherError> =
        guarded {
            val key = existingKey() ?: return Outcome.Failure(CipherError.KeyUnavailable(null))
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, box.iv))
            cipher.updateAAD(associatedData)
            Outcome.Success(cipher.doFinal(box.ciphertext))
        }

    private fun encryptOnce(plaintext: ByteArray, associatedData: ByteArray): Outcome<SealedBox, CipherError> =
        guarded {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            // Keystore generates the IV (randomized encryption is enforced on the key).
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            cipher.updateAAD(associatedData)
            val ciphertext = cipher.doFinal(plaintext)
            Outcome.Success(SealedBox(cipher.iv, ciphertext))
        }

    private inline fun <T> guarded(block: () -> Outcome<T, CipherError>): Outcome<T, CipherError> =
        try {
            block()
        } catch (_: KeyPermanentlyInvalidatedException) {
            Outcome.Failure(CipherError.KeyInvalidated)
        } catch (_: AEADBadTagException) {
            Outcome.Failure(CipherError.AuthenticationFailed)
        } catch (e: java.security.KeyStoreException) {
            Outcome.Failure(CipherError.KeyUnavailable(e))
        } catch (e: GeneralSecurityException) {
            Outcome.Failure(CipherError.Failure(e))
        } catch (e: ProviderException) {
            // Thrown by some Keystore implementations for hardware/keymaster failures.
            Outcome.Failure(CipherError.KeyUnavailable(e))
        } catch (e: IllegalStateException) {
            Outcome.Failure(CipherError.Failure(e))
        }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun existingKey(): SecretKey? {
        cachedKey?.let { return it }
        synchronized(lock) {
            cachedKey?.let { return it }
            val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey
            cachedKey = key
            return key
        }
    }

    private fun getOrCreateKey(): SecretKey {
        existingKey()?.let { return it }
        synchronized(lock) {
            cachedKey?.let { return it }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            val key = generator.generateKey()
            cachedKey = key
            return key
        }
    }

    private fun deleteKey() {
        synchronized(lock) {
            cachedKey = null
            runCatching { keyStore().deleteEntry(KEY_ALIAS) }
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "totp_vault_aes_gcm_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
    }
}
