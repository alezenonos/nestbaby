package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.logbook.ANOTHER_APP
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class PrintChoiceTest {
    private val today = LocalDate.of(2026, 12, 25)

    private fun memory(
        id: String,
        date: LocalDate,
        written: Instant? = null,
    ) = Memory(id, date, YOU, id = id, written = written)

    private val memories =
        listOf(
            memory("today", today),
            memory("first day in", LocalDate.of(2025, 12, 26)),
            memory("a year ago", LocalDate.of(2025, 12, 25)),
        )

    @Test
    fun `nothing is ticked until the parent ticks it`() {
        assertEquals(emptySet<String>(), PrintPicks().ticked(memories, today))
    }

    @Test
    fun `all ticks every memory`() {
        val picks = PrintPicks().choose(PrintChoice.ALL)

        assertEquals(setOf("today", "first day in", "a year ago"), picks.ticked(memories, today))
    }

    @Test
    fun `the last 12 months leave out the same day last year`() {
        val picks = PrintPicks().choose(PrintChoice.YEAR)

        assertEquals(setOf("today", "first day in"), picks.ticked(memories, today))
    }

    @Test
    fun `a tap ticks a memory and another takes it off`() {
        val one = PrintPicks().toggle("today", memories, today)

        assertEquals(setOf("today"), one.ticked(memories, today))
        assertEquals(emptySet<String>(), one.toggle("today", memories, today).ticked(memories, today))
    }

    @Test
    fun `taking one off all leaves the rest, as a choice of one's own`() {
        val picks = PrintPicks().choose(PrintChoice.ALL).toggle("today", memories, today)

        assertEquals(PrintChoice.PICKED, picks.choice)
        assertEquals(setOf("first day in", "a year ago"), picks.ticked(memories, today))
    }

    @Test
    fun `looking at all does not lose what was ticked`() {
        val picks = PrintPicks().toggle("today", memories, today).choose(PrintChoice.ALL).choose(PrintChoice.PICKED)

        assertEquals(setOf("today"), picks.ticked(memories, today))
    }

    @Test
    fun `a memory the other parent deleted is no longer ticked`() {
        val picks = PrintPicks().toggle("today", memories, today)

        assertEquals(emptySet<String>(), picks.ticked(memories.drop(1), today))
    }

    @Test
    fun `pages run from the earliest, on one date in the order written`() {
        val day = LocalDate.of(2026, 5, 1)
        val newestFirst =
            listOf(
                memory("later", today),
                memory("evening", day, Instant.parse("2026-05-01T18:00:00Z")),
                memory("morning", day, Instant.parse("2026-05-01T08:00:00Z")),
            )

        assertEquals(
            listOf("morning", "evening", "later"),
            newestFirst.toPrint(setOf("later", "evening", "morning")).map { it.id },
        )
        assertEquals(listOf("evening"), newestFirst.toPrint(setOf("evening")).map { it.id })
    }

    @Test
    fun `the button says how many memories print`() {
        assertEquals("Print", printLabel(0))
        assertEquals("Print 1 memory", printLabel(1))
        assertEquals("Print 4 memories", printLabel(4))
    }

    @Test
    fun `missing photos are counted before printing`() {
        assertEquals("1 photo isn't on this phone. Print without it?", missingQuestion(1))
        assertEquals("3 photos aren't on this phone. Print without them?", missingQuestion(3))
        assertEquals("1 photo isn't on this phone. Save without it?", missingQuestion(1, "Save"))
    }

    @Test
    fun `paper names the writer, as You means nobody there`() {
        val mine = memory("mine", today)

        assertEquals("Written by Alex", mine.writtenBy("Alex"))
        assertEquals("Written by Sam", mine.copy(by = "Sam").writtenBy("Alex"))
    }

    @Test
    fun `paper names no writer it does not know`() {
        assertNull(memory("mine", today).writtenBy(null))
        assertNull(memory("imported", today).copy(by = ANOTHER_APP).writtenBy("Alex"))
    }
}
