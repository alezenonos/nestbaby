package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.logbook.BornEarly
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** The Growth screen tells of an early birth only when that changes the curves: before 37 weeks, 40 being the term. */
class CurvesTest {
    private val due = LocalDate.of(2026, 11, 20)

    @Test
    fun `the screen tells of a birth before 37 weeks, not of one at 37 weeks`() {
        val early = BornEarly(due.minusDays(22), due)

        assertEquals(early, Curves(early = early).early)
        assertNull(Curves(early = BornEarly(due.minusDays(21), due)).early)
        assertNull(Curves().early)
    }
}
