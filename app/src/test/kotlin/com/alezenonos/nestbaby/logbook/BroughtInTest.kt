package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** How records an import brought in name where they came from. */
class BroughtInTest {
    private val at = LocalDateTime.of(2026, 12, 18, 14, 0)

    @Test
    fun `an entry brought in says so instead of naming who logged it`() {
        val vaccine = Entry.Vaccine(at, ANOTHER_APP, "MMR")
        assertEquals(listOf("Brought in from another app"), vaccine.authorLines())
        assertEquals(
            listOf("Brought in from another app", "Last changed by You"),
            vaccine.copy(changedBy = YOU).authorLines(),
        )
    }

    @Test
    fun `a memory brought in says nothing about where it came from`() {
        val memory = Memory("First smile", LocalDate.of(2026, 11, 20), ANOTHER_APP)
        assertEquals(null, memory.writer)
        assertEquals(emptyList<String>(), memory.authorLines())
        assertEquals(listOf("Last changed by You"), memory.copy(changedBy = YOU).authorLines())
    }

    @Test
    fun `a memory written here names who wrote it`() {
        val memory = Memory("First smile", LocalDate.of(2026, 11, 20), "Sam")
        assertEquals("Sam", memory.writer)
        assertEquals(listOf("Written by Sam"), memory.authorLines())
    }

    @Test
    fun `a guest cannot change what a parent brought in`() {
        assertEquals(false, Entry.Vaccine(at, ANOTHER_APP, "MMR").changeableBy(guest = true))
    }

    @Test
    fun `a timed side stopped at once still shows its minutes`() {
        assertEquals("0 min", Entry.Breastfeed(at, YOU, Side.LEFT, 0, ended = at).detail)
    }
}
