package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class EntryStoreTest {
    private val at = LocalDateTime.of(2026, 12, 18, 15, 40)
    private val nappy = Entry.Nappy(at, "Sam", NappyKind.WET, rash = false)

    @Test
    fun `an added entry can be found`() {
        val store = InMemoryEntryStore(Logbook(emptyList()))
        store.add(nappy)
        assertEquals(nappy, store.book.value.find(nappy.id))
    }

    @Test
    fun `an update records who changed it and keeps who logged it`() {
        val store = InMemoryEntryStore(Logbook(listOf(nappy)))
        store.update(nappy.copy(kind = NappyKind.DRY), by = "You")
        val saved = store.book.value.find(nappy.id) as Entry.Nappy
        assertEquals(NappyKind.DRY, saved.kind)
        assertEquals("You", saved.changedBy)
        assertEquals("Sam", saved.by)
        assertEquals(1, store.book.value.entries.size)
    }

    @Test
    fun `a new entry has not been changed`() {
        assertNull(nappy.changedBy)
    }

    @Test
    fun `delete takes the entry out`() {
        val store = InMemoryEntryStore(Logbook(listOf(nappy)))
        store.delete(nappy.id)
        assertEquals(emptyList<Entry>(), store.book.value.entries)
    }
}
