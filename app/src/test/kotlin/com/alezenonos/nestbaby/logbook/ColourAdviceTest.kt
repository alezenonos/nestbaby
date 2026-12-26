package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

// Expected values follow the nappy photos design: red, black and pale are worth a call to the doctor, and black is
// normal in the first days (day 1 black, changing on days 2 and 3, yellow from day 4, says a hospital's chart).
class ColourAdviceTest {
    private val born = LocalDate.of(2026, 10, 1)

    private fun calls(day: LocalDate) = Colour.entries.filter { it.needsACall(born, day) }

    @Test
    fun `red, black and pale need a call`() {
        assertEquals(listOf(Colour.BLACK, Colour.RED, Colour.GREY), calls(born.plusDays(60)))
    }

    @Test
    fun `black is quiet on the first three days, red and pale are not`() {
        assertEquals(listOf(Colour.RED, Colour.GREY), calls(born))
        assertFalse(Colour.BLACK.needsACall(born, born.plusDays(2)))
        assertTrue(Colour.BLACK.needsACall(born, born.plusDays(3)))
    }

    @Test
    fun `a date before the birth date, as after a correction, is not one of the first days`() {
        assertTrue(Colour.BLACK.needsACall(born, born.minusDays(1)))
    }
}
