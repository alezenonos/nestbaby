package com.alezenonos.nestbaby.photos

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts photos and their keys: a version byte, a random nonce, then AES-256-GCM. The name of what is
 * locked is part of the check, so one photo's file cannot stand in for another's.
 */
object PhotoLock {
    private const val VERSION: Byte = 1
    private const val KEY_BYTES = 32
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val HEADER = 1 + NONCE_BYTES
    private val random = SecureRandom()

    fun newKey(): ByteArray = ByteArray(KEY_BYTES).also(random::nextBytes)

    fun lock(
        plain: ByteArray,
        key: ByteArray,
        name: String,
    ): ByteArray {
        val header = byteArrayOf(VERSION) + ByteArray(NONCE_BYTES).also(random::nextBytes)
        return header + cipher(Cipher.ENCRYPT_MODE, header, key, name).doFinal(plain)
    }

    /** What [locked] holds, or null when [key] or [name] is not the one it was locked with, or it is damaged. */
    fun open(
        locked: ByteArray,
        key: ByteArray,
        name: String,
    ): ByteArray? {
        if (locked.size < HEADER || locked[0] != VERSION) return null
        return try {
            cipher(Cipher.DECRYPT_MODE, locked, key, name).doFinal(locked, HEADER, locked.size - HEADER)
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    /** [photoKey] locked with [familyKey], as the photo's record keeps it. */
    fun lockKey(
        photoKey: ByteArray,
        familyKey: ByteArray,
        photoId: String,
    ): String = Base64.getEncoder().encodeToString(lock(photoKey, familyKey, "$photoId/key"))

    fun openKey(
        lockedKey: String,
        familyKey: ByteArray,
        photoId: String,
    ): ByteArray? =
        try {
            open(Base64.getDecoder().decode(lockedKey), familyKey, "$photoId/key")
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun cipher(
        mode: Int,
        header: ByteArray,
        key: ByteArray,
        name: String,
    ): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, header, 1, NONCE_BYTES))
            updateAAD(name.toByteArray())
        }
}
