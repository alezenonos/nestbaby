package com.alezenonos.nestbaby.photos

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class PhotoLockTest {
    private val key = ByteArray(32) { it.toByte() }
    private val picture = "a picture".toByteArray()

    @Test
    fun `what was locked opens again with the same key and name`() {
        val locked = PhotoLock.lock(picture, key, "p1/small")
        assertArrayEquals(picture, PhotoLock.open(locked, key, "p1/small"))
    }

    @Test
    fun `another key, another name, a changed or a cut file opens nothing`() {
        val locked = PhotoLock.lock(picture, key, "p1/small")
        assertNull(PhotoLock.open(locked, PhotoLock.newKey(), "p1/small"))
        assertNull(PhotoLock.open(locked, key, "p1/full"))
        assertNull(PhotoLock.open(locked.copyOf().also { it[locked.size - 1]++ }, key, "p1/small"))
        assertNull(PhotoLock.open(locked.copyOf(5), key, "p1/small"))
        assertNull(PhotoLock.open(ByteArray(0), key, "p1/small"))
    }

    /** The format, which the backup's check and later versions read: 1, a 12-byte nonce, then AES-256-GCM. */
    @Test
    fun `the format is version 1, the nonce, then standard AES-256-GCM over the name`() {
        val locked = PhotoLock.lock(picture, key, "p1/full")
        assertEquals(1 + 12 + picture.size + 16, locked.size)
        assertEquals(1, locked[0].toInt())
        val plain =
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, locked, 1, 12))
                updateAAD("p1/full".toByteArray())
                doFinal(locked, 13, locked.size - 13)
            }
        assertArrayEquals(picture, plain)
    }

    @Test
    fun `a file of a version this app does not know opens nothing`() {
        val locked = PhotoLock.lock(picture, key, "p1/small")
        assertNull(PhotoLock.open(locked.copyOf().also { it[0] = 2 }, key, "p1/small"))
    }

    @Test
    fun `no two locks and no two keys are the same`() {
        assertFalse(PhotoLock.lock(picture, key, "a").contentEquals(PhotoLock.lock(picture, key, "a")))
        assertFalse(PhotoLock.newKey().contentEquals(PhotoLock.newKey()))
        assertEquals(32, PhotoLock.newKey().size)
    }

    @Test
    fun `a photo's key is locked with the family's key as text, for that photo only`() {
        val photoKey = PhotoLock.newKey()
        val text = PhotoLock.lockKey(photoKey, key, "p1")
        assertEquals(1 + 12 + 32 + 16, Base64.getDecoder().decode(text).size)
        assertArrayEquals(photoKey, PhotoLock.openKey(text, key, "p1"))
        assertNull(PhotoLock.openKey(text, key, "p2"))
        assertNull(PhotoLock.openKey("not base64!", key, "p1"))
    }
}
