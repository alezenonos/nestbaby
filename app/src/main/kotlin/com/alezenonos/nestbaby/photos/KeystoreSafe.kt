package com.alezenonos.nestbaby.photos

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A [KeySafe] over the phone's own key storage, hardware-backed where the phone has it. */
class KeystoreSafe : KeySafe {
    override fun seal(plain: ByteArray): ByteArray {
        // The key storage makes the nonce itself.
        // One at a time: a second new key would replace the first, and what that one sealed would never open.
        val key = synchronized(Companion) { key() ?: newKey() }
        val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, key) }
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun open(sealed: ByteArray): ByteArray? =
        try {
            key()?.takeIf { sealed.size > NONCE_BYTES }?.let { key ->
                val cipher = Cipher.getInstance(CIPHER)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, NONCE_BYTES))
                cipher.doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES)
            }
        } catch (_: GeneralSecurityException) {
            null
        }

    private fun key(): SecretKey? =
        KeyStore.getInstance(STORE).run {
            load(null)
            getKey(NAME, null) as SecretKey?
        }

    private fun newKey(): SecretKey =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
            init(
                KeyGenParameterSpec
                    .Builder(NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .build(),
            )
            generateKey()
        }

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val NAME = "photo-keys"
        const val CIPHER = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
        const val NONCE_BYTES = 12
    }
}
