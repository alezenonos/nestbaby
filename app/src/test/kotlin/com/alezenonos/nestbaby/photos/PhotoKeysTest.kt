package com.alezenonos.nestbaby.photos

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class PhotoKeysTest {
    @TempDir lateinit var folder: File
    private val files by lazy { PhotoFiles(folder) }
    private val old = FamilyKey("k1", ByteArray(32) { 1 }, inUse = false)
    private val current = FamilyKey("k2", ByteArray(32) { 2 }, inUse = true)

    private fun keys(safe: KeySafe = TestSafe) = PhotoKeys(files, safe)

    @Test
    fun `saved keys are there after a restart, for their own family only`() {
        keys().save("fam1", listOf(old, current), files.turn)
        val again = keys()
        assertArrayEquals(old.secret, again.withId("fam1", "k1")?.secret)
        assertEquals("k2", again.inUse("fam1")?.id)
        assertArrayEquals(current.secret, again.inUse("fam1")?.secret)
        assertNull(again.withId("fam1", "k3"))
        assertNull(again.withId("fam2", "k1"))
        assertNull(again.inUse("fam2"))
    }

    @Test
    fun `keys are never written as they are`() {
        keys().save("fam1", listOf(current), files.turn)
        val secret =
            java.util.Base64
                .getEncoder()
                .encodeToString(current.secret)
        assertFalse(String(files.keys()!!).contains(secret))
    }

    @Test
    fun `once cleared they are gone, also from memory, and a late answer does not bring them back`() {
        val one = keys()
        one.save("fam1", listOf(current), files.turn)
        val before = files.turn
        files.clear()
        assertNull(one.inUse("fam1"))
        one.save("fam1", listOf(current), before)
        assertNull(one.inUse("fam1"))
    }

    @Test
    fun `the phone's key storage, which is slow, opens the keys once and not for each photo`() {
        var opened = 0
        val counting =
            object : KeySafe by TestSafe {
                override fun open(sealed: ByteArray): ByteArray? = TestSafe.open(sealed).also { opened++ }
            }
        files.clear()
        val one = keys(counting)
        one.save("fam1", listOf(current), files.turn)
        assertEquals("k2", one.inUse("fam1")?.id)
        assertEquals(0, opened, "just saved, so still in memory")
        val restarted = keys(counting)
        repeat(3) { assertEquals("k2", restarted.inUse("fam1")?.id) }
        assertEquals(1, opened)
    }

    @Test
    fun `keys the phone can no longer open count as none`() {
        keys().save("fam1", listOf(current), files.turn)
        val lost =
            object : KeySafe by TestSafe {
                override fun open(sealed: ByteArray): ByteArray? = null
            }
        assertNull(keys(lost).inUse("fam1"))
    }
}

/** Stands in for the phone's key storage: turns every bit over. */
internal object TestSafe : KeySafe {
    private fun turned(bytes: ByteArray) = ByteArray(bytes.size) { (bytes[it].toInt() xor 0xFF).toByte() }

    override fun seal(plain: ByteArray) = turned(plain)

    override fun open(sealed: ByteArray): ByteArray? = turned(sealed)
}
