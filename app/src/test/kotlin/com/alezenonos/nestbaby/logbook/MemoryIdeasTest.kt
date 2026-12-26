package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

// Expected values follow the sketches the owner chose on 2026-12-26.
class MemoryIdeasTest {
    private val today = LocalDate.of(2026, 12, 20)

    private fun memory(
        title: String,
        daysAgo: Long = 0,
    ) = Memory(title, today.minusDays(daysAgo), YOU)

    private fun nappyIdea(vararg memories: Memory) = memoryIdeas("Mia", memories.toList()).first().first()

    @Test
    fun `the first ideas are a new nappy size, new clothes, something new and a laugh`() {
        assertEquals(
            listOf("New nappy size", "New clothes size", "Something new Mia does", "What made us laugh"),
            memoryIdeas("Mia", emptyList()).first(),
        )
    }

    @Test
    fun `more ideas come four at a time, none of them twice`() {
        val ideas = memoryIdeas("Mia", emptyList())
        assertEquals(listOf(4, 4, 4), ideas.map { it.size })
        assertEquals(12, ideas.flatten().toSet().size)
    }

    @Test
    fun `no idea names a first, an age or he or she`() {
        val words = memoryIdeas("Mia", emptyList()).flatten().flatMap { it.lowercase().split(" ") }
        assertTrue(words.none { it in setOf("first", "month", "months", "week", "weeks", "he", "she", "his", "her") })
    }

    @Test
    fun `every idea can be saved as a title as it is`() {
        assertTrue(memoryIdeas("Mia", emptyList()).flatten().all { memory(it).canSave(today) })
    }

    @Test
    fun `the sizes to pick from are 1 to 8`() {
        assertEquals((1..8).toList(), NAPPY_SIZES.toList())
        assertEquals("Nappy size 4", nappySizeTitle(4))
    }

    @Test
    fun `after a saved nappy size, the idea is the size after it`() {
        assertEquals("Nappy size 2", nappyIdea(memory("Nappy size 1")))
        assertEquals("Nappy size 5", nappyIdea(memory("Nappy size 4")))
        assertEquals("Nappy size 8", nappyIdea(memory("Nappy size 7")))
    }

    @Test
    fun `the size with the latest date counts, whatever order they come in`() {
        assertEquals("Nappy size 5", nappyIdea(memory("Nappy size 3", daysAgo = 90), memory("Nappy size 4")))
        assertEquals("Nappy size 5", nappyIdea(memory("Nappy size 4"), memory("Nappy size 3", daysAgo = 90)))
    }

    @Test
    fun `a size typed by hand counts too, in any case`() {
        assertEquals("Nappy size 3", nappyIdea(memory("nappy SIZE 2")))
    }

    @Test
    fun `after the last size, or a title with other words, it asks again`() {
        val sizes = listOf("Nappy size 8", "Nappy size 9", "Nappy size 0", "Nappy size 12")
        val others = sizes + listOf("Nappy size 4 at last", "First smile")
        assertEquals(others.map { "New nappy size" }, others.map { nappyIdea(memory(it)) })
    }
}
