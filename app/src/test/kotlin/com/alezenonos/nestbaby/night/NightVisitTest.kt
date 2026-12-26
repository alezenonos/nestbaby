package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** When the night screen is on show: from opening the app at night until Close, or until the morning. */
class NightVisitTest {
    private fun at(
        hour: Int,
        minute: Int = 0,
        day: Int = 25,
    ): LocalDateTime = LocalDateTime.of(2026, 12, day, hour, minute)

    @Test
    fun `it opens by itself at night only`() {
        assertTrue(NightVisit(at(2)).shows(at(2)))
        assertFalse(NightVisit(at(12)).shows(at(12)))
    }

    /** Someone logging the last bottle at 21:59 is not interrupted. */
    @Test
    fun `it does not come up over an app opened before the night began`() {
        assertFalse(NightVisit(at(21, 59)).shows(at(22, 1)))
        assertTrue(NightVisit(at(21, 59)).back(at(22, 5)).shows(at(22, 5)))
    }

    @Test
    fun `it goes in the morning`() {
        assertFalse(NightVisit(at(6, 59)).shows(at(7)))
    }

    @Test
    fun `closed, it stays away until the app is opened again`() {
        val closed = NightVisit(at(2)).copy(closed = true)
        assertFalse(closed.shows(at(3)))
        assertTrue(closed.back(at(4)).shows(at(4)))
    }

    @Test
    fun `it keeps the step for half an hour, and starts again after sleep`() {
        val second = NightVisit(at(2)).go(NightStage.THEN, at(2, 10))
        assertEquals(NightStage.THEN, second.back(at(2, 39)).stage)
        assertEquals(NightStage.FIRST, second.back(at(2, 40)).stage)
        // Looking at the screen is not using it: the half hour counts from the last tap.
        assertEquals(NightStage.FIRST, second.back(at(2, 39)).back(at(2, 41)).stage)
        assertEquals(NightStage.FIRST, second.go(NightStage.ASLEEP, at(2, 15)).back(at(2, 16)).stage)
    }

    @Test
    fun `the last feed is told in small print, unless it is long ago`() {
        val bottle = Entry.Bottle(at(20, 40, day = 24), "Alex", 240, Milk.FORMULA)
        assertEquals("Last fed 20:40, 240 ml", lastFedText(Logbook(listOf(bottle)), at(2)))
        assertEquals("Last fed 20:40", lastFedText(Logbook(listOf(bottle.copy(millilitres = 0))), at(2)))
        assertNull(lastFedText(Logbook(listOf(bottle)), at(20, 41)))
        assertNull(lastFedText(Logbook(emptyList()), at(2)))
    }
}
