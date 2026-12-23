package com.alezenonos.nestbaby.family

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Issue 103: the rules are the ones a baby is created with. */
class BabyCorrectionTest {
    private val today = LocalDate.of(2026, 12, 18)
    private val born = LocalDate.of(2026, 10, 16)

    @Test
    fun `a profile needs a name of 1 to 100 characters and a birth date not after today`() {
        assertNull(babyProblem("Mia", born, today))
        assertNull(babyProblem("a".repeat(100), today, today))
        assertEquals("Enter your baby's name.", babyProblem("  ", born, today))
        assertEquals("Enter your baby's name.", babyProblem("a".repeat(101), born, today))
        val date = "Pick the birth date. It can't be in the future."
        assertEquals(date, babyProblem("Mia", null, today))
        assertEquals(date, babyProblem("Mia", today.plusDays(1), today))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a correction is saved, trimmed, on the family's own baby, and a wrong one is not`() =
        runTest {
            val saved = mutableListOf<Triple<String, String?, LocalDate?>>()
            val family = MutableStateFlow(FamilyView("alex", "fam", "child", "Mai", born, isOwner = true, emptyList()))
            val baby =
                BabyCorrection(family, backgroundScope, { today }) { child, name, date ->
                    saved += Triple(child, name, date)
                }
            val before = "Mai" to born
            assertTrue(baby.save(before, " Mia ", born.minusDays(1)))
            assertFalse(baby.save(before, " ", born))
            assertFalse(baby.save(before, "Mia", today.plusDays(1)))
            testScheduler.runCurrent()
            advanceUntilIdle()
            assertEquals(listOf(Triple("child", "Mia", born.minusDays(1))), saved)

            // What was not changed is not written, so it cannot undo the other parent's correction.
            saved.clear()
            assertTrue(baby.save(before, "Mia", born))
            assertTrue(baby.save(before, "Mai", born.minusDays(1)))
            assertTrue(baby.save(before, "Mai", born))
            testScheduler.runCurrent()
            advanceUntilIdle()
            assertEquals(listOf(Triple("child", "Mia", null), Triple("child", null, born.minusDays(1))), saved)
        }
}
