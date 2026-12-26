package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.reports.Part
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Design (2026-12-23-private-reports-design.md): forms left unsaved, for feeding, nappies, growth and memories. */
class LogChoiceTest {
    @Test
    fun `leaving a form counts under its part, and a health form or the timer never counts`() {
        val counted = LogChoice.entries.filter { it.part != null }.groupBy { it.part }

        val expected =
            mapOf(
                Part.FEEDING to listOf(LogChoice.BREASTFEED, LogChoice.BOTTLE, LogChoice.SOLIDS),
                Part.NAPPIES to listOf(LogChoice.NAPPY),
                Part.GROWTH to listOf(LogChoice.GROWTH),
                Part.MEMORIES to listOf(LogChoice.MEMORY),
            )
        assertEquals(expected, counted)
    }
}
