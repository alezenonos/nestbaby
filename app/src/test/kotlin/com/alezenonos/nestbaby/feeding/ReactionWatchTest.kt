package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.FoodMark
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Taste
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

// Expected values follow the approved plan of 2026-12-25: after a reaction is saved, with a new meal or added to an
// old one, the parent is asked about it once; the meal itself is saved as always.
class ReactionWatchTest {
    private val noon = LocalDateTime.of(2026, 12, 18, 12, 0)
    private val plain = Entry.Solids(noon, "You", "Egg, Pear")
    private val reacted = plain.copy(marks = listOf(FoodMark("Egg", reaction = "Red cheeks")))
    private val noticed = mutableListOf<List<String>>()

    private fun watch(vararg entries: Entry) =
        ReactionWatch(InMemoryEntryStore(Logbook(entries.toList())), { listOf("Pear") }) { noticed += it }

    @Test
    fun `a new meal with a reaction is saved and asked about`() {
        val store = watch()
        store.add(reacted)
        assertEquals(listOf<Entry>(reacted), store.book.value.entries)
        assertEquals(listOf(listOf("Egg")), noticed)
    }

    @Test
    fun `a reaction added later is asked about, and not again at the next edit`() {
        val store = watch(plain)
        store.update(reacted, by = "You")
        store.update(reacted.copy(marks = listOf(FoodMark("Egg", Taste.OK, "Red cheeks"))), by = "You")
        assertEquals(listOf(listOf("Egg")), noticed)
        store.update(reacted, by = "You", original = plain)
        assertEquals(listOf(listOf("Egg"), listOf("Egg")), noticed)
    }

    @Test
    fun `nothing else is asked about`() {
        val store = watch()
        store.add(plain)
        store.add(Entry.Vaccine(noon, "You", "MMR"))
        store.add(plain.copy(id = "other", marks = listOf(FoodMark("Pear", reaction = ""))))
        store.delete("other")
        assertEquals(emptyList<List<String>>(), noticed)
        assertEquals(2, store.book.value.entries.size)
    }
}
