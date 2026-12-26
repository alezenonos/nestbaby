package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Expected values from the health profile design: what a carer sees on Today and on the forms. */
class CareTest {
    private val now = LocalDateTime.of(2026, 12, 20, 11, 42)
    private val egg = HealthItem(HealthKind.ALLERGY, "Egg", shared = true)
    private val penicillin = HealthItem(HealthKind.ALLERGY, "Penicillin", shared = true)
    private val rash = HealthItem(HealthKind.CONDITION, "Nappy rash", cream = "Barrier cream", shared = true)
    private val reflux = HealthItem(HealthKind.CONDITION, "Reflux", shared = true)

    @Test
    fun `the forms name every allergy on one line, and say nothing when there is none`() {
        assertEquals("Allergies: Egg, Penicillin", listOf(penicillin, rash, egg).allergyLine())
        assertNull(listOf(rash).allergyLine())
    }

    @Test
    fun `a guest sees every current condition, a parent only those with a cream`() {
        val better = rash.copy(endedOn = LocalDate.of(2026, 12, 1), id = "better")
        val items = listOf(reflux, better, egg, rash)
        assertEquals(listOf(rash, reflux), items.onToday(guest = true))
        assertEquals(listOf(rash), items.onToday(guest = false))
    }

    @Test
    fun `the last cream is the newest of that name, whoever logged it and however it was typed`() {
        val early = Entry.Cream(now.minusHours(5), YOU, "Barrier cream")
        val late = Entry.Cream(now.minusHours(2), "Sam", " barrier CREAM ")
        val other = Entry.Cream(now.minusHours(1), YOU, "Emollient")
        val book = Logbook(listOf(early, other, late))
        assertEquals(late, book.lastCream("Barrier cream "))
        assertNull(book.lastCream("Zinc"))
        assertEquals(listOf("Emollient", " barrier CREAM ", "Barrier cream"), book.creamNames())
    }

    @Test
    fun `a second tap within a minute is a slip`() {
        assertTrue(justApplied(Duration.ofSeconds(59)))
        assertFalse(justApplied(Duration.ofSeconds(60)))
        assertFalse(justApplied(null))
    }

    @Test
    fun `a moment names its day once it is not today`() {
        assertEquals("at 09:05", momentText(LocalDateTime.of(2026, 12, 20, 9, 5), now))
        assertEquals("yesterday at 23:38", momentText(LocalDateTime.of(2026, 12, 19, 23, 38), now))
        assertEquals("on 2026-12-18 at 11:42", momentText(LocalDateTime.of(2026, 12, 18, 11, 42), now))
    }
}
