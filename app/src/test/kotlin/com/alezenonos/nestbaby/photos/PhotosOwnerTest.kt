package com.alezenonos.nestbaby.photos

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class PhotosOwnerTest {
    @TempDir lateinit var folder: File
    private val files by lazy {
        val place = File(folder, "photos")
        PhotoFiles(place, onCleared = { cleared++ }).also { it.save("p1", PhotoSize.FULL, byteArrayOf(1)) }
    }
    private var cleared = 0
    private val here get() = files.here(PhotoSize.FULL)

    // A new one each time, as after the app restarts.
    private val owner get() = PhotosOwner(File(folder, "owner"), files)

    @Test
    fun `when the server ends the session the photos stay for the same parent`() {
        owner.use("mia")
        owner.phoneCleared()
        owner.use("mia")
        assertEquals(setOf("p1"), here)
        assertEquals(0, cleared, "nor is it forgotten which of them are in a saved copy")
    }

    @Test
    fun `when the parent signs out the photos go`() {
        owner.use("mia")
        owner.letGo()
        assertEquals(setOf("p1"), here, "not before the phone is cleared")
        owner.phoneCleared()
        assertEquals(emptySet<String>(), here)
        assertEquals(1, cleared)
    }

    @Test
    fun `a round still running while the parent signs out does not keep the photos`() {
        val owner = owner
        owner.use("mia")
        owner.letGo()
        owner.use("mia")
        owner.phoneCleared()
        assertEquals(emptySet<String>(), here)
        owner.use("mia")
        files.save("p2", PhotoSize.FULL, byteArrayOf(2))
        owner.phoneCleared()
        assertEquals(setOf("p2"), here, "signed in again, the photos are theirs again")
    }

    @Test
    fun `another parent on this phone does not get the photos`() {
        owner.use("mia")
        owner.phoneCleared()
        owner.use("sam")
        assertEquals(emptySet<String>(), here)
    }

    @Test
    fun `photos nobody is noted for go when the phone is cleared`() {
        owner.phoneCleared()
        assertEquals(emptySet<String>(), here)
    }

    @Test
    fun `photos added before the note was kept stay with who is signed in`() {
        owner.use("mia")
        assertEquals(setOf("p1"), here)
    }
}
