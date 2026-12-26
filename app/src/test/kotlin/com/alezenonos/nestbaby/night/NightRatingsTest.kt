package com.alezenonos.nestbaby.night

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** The morning question: 07:00 until noon, about the night before (design). */
class NightRatingsTest {
    // A Friday.
    private val today = LocalDate.of(2026, 12, 25)
    private val lastNight = today.minusDays(1)

    @Test
    fun `it asks about last night from seven until noon`() {
        assertNull(nightToRate(today.atTime(6, 59)))
        assertEquals(lastNight, nightToRate(today.atTime(7, 0)))
        assertEquals(lastNight, nightToRate(today.atTime(11, 59)))
        assertNull(nightToRate(today.atTime(12, 0)))
        assertNull(nightToRate(LocalDateTime.of(2026, 12, 25, 23, 0)))
    }

    @Test
    fun `the week is the seven nights up to last night, with gaps where nobody answered`() {
        val ratings =
            mapOf(
                lastNight to Effort.EASY,
                today.minusDays(3) to Effort.HARD,
                today.minusDays(7) to Effort.SOME,
                today.minusDays(8) to Effort.HARD,
            )
        val week = weekOf(lastNight, ratings)
        assertEquals(listOf(Effort.SOME, null, null, null, Effort.HARD, null, Effort.EASY), week.map { it.effort })
        assertEquals(listOf("Fri", "Sat", "Sun", "Mon", "Tue", "Wed", "Thu"), week.map { it.day })
    }

    @Test
    fun `the week is read out night by night`() {
        val week = weekOf(lastNight, mapOf(lastNight to Effort.EASY, today.minusDays(3) to Effort.HARD))
        assertEquals("Last 7 nights: Tue hard, Thu easy", weekText(week))
    }

    @Test
    fun `an easier night has a lower bar`() {
        assertEquals(listOf("Easy", "Some effort", "Hard"), Effort.entries.map { it.label })
        assertEquals(Effort.entries.map { it.bar }.sorted(), Effort.entries.map { it.bar })
    }

    @Test
    fun `both phones give a night the same id, and no other night or baby has it`() {
        assertEquals(ratingId("child-1", lastNight), ratingId("child-1", lastNight))
        assertNotEquals(ratingId("child-1", lastNight), ratingId("child-1", today))
        assertNotEquals(ratingId("child-1", lastNight), ratingId("child-2", lastNight))
    }
}
