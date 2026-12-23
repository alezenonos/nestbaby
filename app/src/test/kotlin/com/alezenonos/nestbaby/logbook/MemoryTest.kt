package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class MemoryTest {
    private val today = LocalDate.of(2026, 12, 20)

    private fun memory(
        title: String = "First smile",
        date: LocalDate = today,
        note: String = "",
        written: Instant? = null,
    ) = Memory(title, date, YOU, note, written = written)

    @Test
    fun `a titled memory from today or before can be saved`() {
        assertTrue(memory().canSave(today))
        assertTrue(memory(date = today.minusYears(1)).canSave(today))
    }

    @Test
    fun `a memory needs a title`() {
        assertFalse(memory(title = "").canSave(today))
        assertFalse(memory(title = "   ").canSave(today))
    }

    @Test
    fun `a title can be 1 to 200 characters but not 201`() {
        assertTrue(memory(title = "a").canSave(today))
        assertTrue(memory(title = "a".repeat(200)).canSave(today))
        assertFalse(memory(title = "a".repeat(201)).canSave(today))
    }

    @Test
    fun `spaces around the title do not count towards its length`() {
        assertTrue(memory(title = " " + "a".repeat(200) + " ").canSave(today))
    }

    @Test
    fun `a note can be 10000 characters but not 10001`() {
        assertTrue(memory(note = "a".repeat(10_000)).canSave(today))
        assertFalse(memory(note = "a".repeat(10_001)).canSave(today))
    }

    @Test
    fun `a memory cannot be dated after today`() {
        assertFalse(memory(date = today.plusDays(1)).canSave(today))
    }

    @Test
    fun `tidied trims the title and the note`() {
        val tidy = memory(title = "  First smile ", note = "\n At bath time.  ").tidied()
        assertEquals("First smile", tidy.title)
        assertEquals("At bath time.", tidy.note)
    }

    @Test
    fun `memories are shown newest date first`() {
        val older = memory(title = "Came home", date = today.minusDays(60))
        val newer = memory(title = "First smile", date = today.minusDays(2))
        assertEquals(listOf(newer, older), listOf(older, newer).newestFirst())
    }

    @Test
    fun `on the same date the one written last comes first`() {
        val morning = memory(title = "Morning", written = Instant.parse("2026-12-20T08:00:00Z"))
        val evening = memory(title = "Evening", written = Instant.parse("2026-12-20T18:00:00Z"))
        assertEquals(listOf(evening, morning), listOf(morning, evening).newestFirst())
    }

    @Test
    fun `a memory not yet saved anywhere counts as written last`() {
        val saved = memory(title = "Saved", written = Instant.parse("2026-12-20T18:00:00Z"))
        val justWritten = memory(title = "Just written")
        assertEquals(listOf(justWritten, saved), listOf(saved, justWritten).newestFirst())
    }

    @Test
    fun `an added memory is shown first on its date`() {
        val store = InMemoryMemoryStore(listOf(memory(title = "Old", date = today.minusDays(1))))
        val added = memory(title = "New")
        store.add(added)
        assertEquals(listOf("New", "Old"), store.memories.value.map { it.title })
    }

    @Test
    fun `a second memory added on the same date is shown above the first`() {
        val store = InMemoryMemoryStore(emptyList())
        store.add(memory(title = "First"))
        store.add(memory(title = "Second"))
        assertEquals(listOf("Second", "First"), store.memories.value.map { it.title })
    }

    @Test
    fun `an edit replaces the memory and records who changed it`() {
        val first = memory(title = "First smile")
        val store = InMemoryMemoryStore(listOf(first))
        store.update(first.copy(title = "First real smile"), by = "Sam")
        val shown = store.memories.value.single()
        assertEquals("First real smile", shown.title)
        assertEquals("Sam", shown.changedBy)
        assertEquals(first.id, shown.id)
    }

    @Test
    fun `an edit that moves the date moves the memory`() {
        val a = memory(title = "A", date = today.minusDays(1))
        val b = memory(title = "B", date = today.minusDays(2))
        val store = InMemoryMemoryStore(listOf(a, b))
        store.update(b.copy(date = today), by = YOU)
        assertEquals(listOf("B", "A"), store.memories.value.map { it.title })
    }

    @Test
    fun `a delete removes only that memory`() {
        val a = memory(title = "A")
        val b = memory(title = "B")
        val store = InMemoryMemoryStore(listOf(a, b))
        store.delete(a.id)
        assertEquals(listOf(b), store.memories.value)
    }

    @Test
    fun `withId gives the memory with the id or null`() {
        val a = memory(title = "A")
        assertEquals(a, listOf(a).withId(a.id))
        assertNull(listOf(a).withId("missing"))
    }

    @Test
    fun `a memory says who wrote it`() {
        assertEquals(listOf("Written by Sam"), Memory("First smile", today, "Sam").authorLines())
    }

    @Test
    fun `a changed memory also says who last changed it`() {
        val changed = Memory("First smile", today, "Sam", changedBy = YOU)
        assertEquals(listOf("Written by Sam", "Last changed by You"), changed.authorLines())
    }

    @Test
    fun `a memory changed only by whoever wrote it does not repeat their name`() {
        assertEquals(listOf("Written by You"), Memory("First smile", today, YOU, changedBy = YOU).authorLines())
    }
}
