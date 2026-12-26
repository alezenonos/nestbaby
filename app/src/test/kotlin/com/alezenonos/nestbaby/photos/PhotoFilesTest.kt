package com.alezenonos.nestbaby.photos

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class PhotoFilesTest {
    @TempDir lateinit var folder: File
    private val files get() = PhotoFiles(File(folder, "photos"))
    private val some = byteArrayOf(1, 2, 3)

    @Test
    fun `a saved file reads back, also after the app restarts`() {
        assertTrue(files.save("p1", PhotoSize.SMALL, some))
        assertArrayEquals(some, files.read("p1", PhotoSize.SMALL))
        assertNull(files.read("p1", PhotoSize.FULL))
        assertNull(files.read("p2", PhotoSize.SMALL))
    }

    @Test
    fun `it knows which photos are here and which still wait to upload`() {
        files.save("p1", PhotoSize.SMALL, some)
        files.save("p2", PhotoSize.FULL, some)
        files.setWaiting("p2", true)
        assertEquals(setOf("p1"), files.here())
        assertEquals(setOf("p2"), files.waiting())
        files.setWaiting("p2", false)
        assertEquals(emptySet<String>(), files.waiting())
    }

    @Test
    fun `it knows how large the full photos are`() {
        files.save("p1", PhotoSize.FULL, some)
        files.save("p1", PhotoSize.SMALL, ByteArray(9))
        files.save("p2", PhotoSize.SMALL, some)
        assertEquals(mapOf("p1" to 3L), files.fullSizes)
    }

    @Test
    fun `keeping some photos removes every file of the others, and leaves the family's keys`() {
        val one = files
        listOf("p1", "p2").forEach { id ->
            PhotoSize.entries.forEach { one.save(id, it, some) }
            one.setWaiting(id, true)
        }
        one.saveKeys(some)
        one.keepOnly(setOf("p1"))
        assertEquals(setOf("p1"), one.here())
        assertEquals(setOf("p1"), one.waiting())
        assertNull(one.read("p2", PhotoSize.FULL))
        assertArrayEquals(some, one.keys())
    }

    @Test
    fun `clearing leaves nothing, and what a download began before it cannot be saved after it`() {
        val one = files
        one.save("p1", PhotoSize.SMALL, some)
        one.saveKeys(some)
        val before = one.turn
        one.clear()
        assertTrue(one.turn > before, "it goes up when everything is cleared")
        assertEquals(emptyList<File>(), folder.walk().filter { it.isFile }.toList())
        assertFalse(one.save("p1", PhotoSize.SMALL, some, before))
        assertFalse(one.saveKeys(some, before))
        assertNull(one.keys())
        assertEquals(emptySet<String>(), one.here())
        assertTrue(one.save("p1", PhotoSize.SMALL, some))
        assertEquals(setOf("p1"), one.here())
    }

    @Test
    fun `when the phone cannot write, saving says so`() {
        File(folder, "photos").writeText("")
        assertFalse(files.save("p1", PhotoSize.SMALL, some))
    }

    @Test
    fun `screens hear about every change`() {
        val one = files
        val seen = mutableListOf(one.changes.value)
        val steps =
            listOf<() -> Unit>(
                { one.save("p1", PhotoSize.SMALL, some) },
                { one.setWaiting("p1", true) },
                { one.setWaiting("p1", false) },
                { one.keepOnly(emptySet()) },
                { one.clear() },
            )
        steps.forEach { step ->
            step()
            assertTrue(one.changes.value > seen.last(), "it goes up with every change")
            seen += one.changes.value
        }
        // Nothing to remove: nothing to say.
        one.keepOnly(emptySet())
        assertEquals(seen.last(), one.changes.value)
    }
}
