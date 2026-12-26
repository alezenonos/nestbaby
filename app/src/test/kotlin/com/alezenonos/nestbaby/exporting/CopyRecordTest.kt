package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.reminders.MemoryKeyValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Save a copy design, "The reminder": what is in a copy, when the card shows, and at most once a week. */
class CopyRecordTest {
    private val phone = MemoryKeyValues()
    private val today = LocalDate.of(2026, 12, 26)
    private val photos = listOf("p1", "p2", "p3").map { Photo(it, "m") }

    private fun CopyRecord.missing() = state.value.missing(photos, full = setOf("p1", "p2", "p3"))

    @Test
    fun `at first no photo is in a copy, and the card shows at once`() {
        val record = CopyRecord(phone)
        assertEquals(3, record.missing())
        assertTrue(record.state.value.due(today))
    }

    @Test
    fun `photos this phone does not have in full, or that the other parent added, are not counted`() {
        val others = listOf(Photo("a", "m"), Photo("b", "m", mine = false), Photo("c", "m"))
        assertEquals(1, CopiedPhotos().missing(others, full = setOf("b", "c")))
        assertEquals(0, CopiedPhotos().missing(emptyList(), full = setOf("b", "c")))
    }

    @Test
    fun `a copy counts for the photos in it, also after the app restarts, and a new photo waits a week`() {
        CopyRecord(phone).saved(listOf("p1", "p2"), today)
        val record = CopyRecord(phone)
        assertEquals(1, record.missing())
        assertFalse(record.state.value.due(today))
        assertFalse(record.state.value.due(LocalDate.of(2027, 1, 1)))
        assertTrue(record.state.value.due(LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun `the last copy is the one that counts, for the parent is told older ones can go`() {
        val record = CopyRecord(phone)
        record.saved(listOf("p1", "p2"), today)
        record.saved(listOf("p3"), today)
        assertEquals(2, record.missing())
        record.saved(emptyList(), today)
        assertEquals(3, record.missing())
        assertEquals(3, CopyRecord(phone).missing())
    }

    @Test
    fun `not now hides the card for a week and changes nothing about the photos`() {
        CopyRecord(phone).saved(listOf("p1"), LocalDate.of(2026, 12, 1))
        CopyRecord(phone).later(today)
        val record = CopyRecord(phone)
        assertEquals(2, record.missing())
        assertFalse(record.state.value.due(LocalDate.of(2027, 1, 1)))
        assertTrue(record.state.value.due(LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun `signing out leaves nothing for the next parent`() {
        val record = CopyRecord(phone)
        record.saved(listOf("p1"), today)
        record.clear()
        assertEquals(CopiedPhotos(), record.state.value)
        assertEquals(CopiedPhotos(), CopyRecord(phone).state.value)
    }

    @Test
    fun `a date that cannot be read hides nothing`() {
        phone.put("quiet_until", "soon")
        assertTrue(CopyRecord(phone).state.value.due(today))
    }
}
