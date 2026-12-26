package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.reminders.MemoryKeyValues
import kotlinx.coroutines.launch
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

// Expected values follow the nappy photos design: a photo is on the nappy, not on a memory; a photo taken in the app
// leaves no file behind; photos over 30 days old are asked about, and again 30 days after "Keep them".
class NappyPhotosTest : FamilyPhotosSetup() {
    @Test
    fun `a photo on a nappy is kept under the nappy, and its own file is dropped once it is in the app`() =
        test {
            val photos = backgroundScope.photos()
            photos.addToNappy("e1", "beach")
            val row = table.stored.value.single()
            assertEquals(listOf(null, "e1"), listOf(row.memoryId, row.entryId))
            assertEquals(mapOf("e1" to listOf(Photo(row.id, "e1", waiting = true))), photos.photos.value)
            assertEquals(listOf("beach"), pictures.dropped)
        }

    @Test
    fun `a photo on a memory is not on a nappy`() =
        test {
            backgroundScope.photos().add("m1", listOf("beach"))
            val row = table.stored.value.single()
            assertEquals(listOf("m1", null), listOf(row.memoryId, row.entryId))
        }

    @Test
    fun `a photo for a nappy that was never saved leaves nothing, not even the file`() =
        test {
            val photos = backgroundScope.photos()
            val said = mutableListOf<String>()
            backgroundScope.launch { photos.problems.collect { said += it } }
            photos.addToNappy("e2", "beach")
            assertEquals(emptyList<PhotoRow>(), table.stored.value)
            assertEquals(listOf("beach"), pictures.dropped)
            assertEquals(emptyList<String>(), said)
        }

    @Test
    fun `a photo that cannot be read is said, and its file goes too`() =
        test {
            val photos = backgroundScope.photos()
            val said = mutableListOf<String>()
            backgroundScope.launch { photos.problems.collect { said += it } }
            photos.addToNappy("e1", "broken")
            assertEquals(listOf(NOT_ADDED), said)
            assertEquals(listOf("broken"), pictures.dropped)
            assertEquals(0, photos.leavingCount())
        }

    @Test
    fun `a photo taken off the form before it is saved is dropped`() =
        test {
            backgroundScope.photos().drop("beach")
            assertEquals(listOf("beach"), pictures.dropped)
        }

    private val today = LocalDate.of(2027, 1, 23)

    private fun nappy(
        id: String,
        on: LocalDate,
    ) = Entry.Nappy(on.atTime(8, 10), "Sam", NappyKind.DIRTY, rash = false, id = id)

    private val book =
        Logbook(
            listOf(
                nappy("30 days", today.minusDays(30)),
                nappy("31 days", today.minusDays(31)),
                nappy("plain", today.minusDays(40)),
                nappy("new", today),
                Entry.Vaccine(today.atTime(9, 0), "Sam", "MMR", id = "vaccine"),
            ),
        )
    private val photos = listOf("30 days", "31 days", "new", "memory").associateWith { listOf(Photo("p-$it", it)) }

    @Test
    fun `the list for the doctor has the nappies with a photo, newest first`() {
        assertEquals(listOf("new", "30 days", "31 days"), book.nappiesWithPhoto(photos).map { it.id })
        val gone = mapOf("new" to emptyList<Photo>(), "memory" to listOf(Photo("p", "memory")))
        assertEquals(emptyList<Entry.Nappy>(), book.nappiesWithPhoto(gone))
    }

    @Test
    fun `a nappy that turns out not to be dirty keeps no photo`() {
        val draft = PhotoDraft(picked = listOf("beach"))
        val dirty = nappy("n", today)
        val saved = listOf(Photo("p", "n"))
        assertEquals(draft, draft.on(dirty, saved))
        assertEquals(PhotoDraft(removed = setOf("p")), draft.on(dirty.copy(kind = NappyKind.WET), saved))
    }

    @Test
    fun `only photos over 30 days old are asked about`() {
        val nappies = book.nappiesWithPhoto(photos)
        assertEquals(listOf("31 days"), nappies.toAskAbout(today, quietUntil = null).map { it.id })
    }

    @Test
    fun `after "Keep them" the question comes back 30 days later`() {
        val nappies = book.nappiesWithPhoto(photos)
        val question = OldPhotos(MemoryKeyValues())
        question.keep(today)
        val until = question.quietUntil.value
        assertEquals(LocalDate.of(2027, 2, 22), until)
        assertEquals(emptyList<Entry.Nappy>(), nappies.toAskAbout(LocalDate.of(2027, 2, 21), until))
        assertEquals(3, nappies.toAskAbout(LocalDate.of(2027, 2, 23), until).size)
        assertEquals(2, nappies.toAskAbout(LocalDate.of(2027, 2, 22), until).size)
    }

    @Test
    fun `the answer outlives the app, but not a sign-out`() {
        val phone = MemoryKeyValues()
        OldPhotos(phone).keep(today)
        assertEquals(LocalDate.of(2027, 2, 22), OldPhotos(phone).quietUntil.value)
        val question = OldPhotos(phone)
        question.clear()
        assertNull(question.quietUntil.value)
        assertNull(OldPhotos(phone).quietUntil.value)
    }
}
