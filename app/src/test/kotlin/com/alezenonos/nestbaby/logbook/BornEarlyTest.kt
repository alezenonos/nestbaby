package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate

/**
 * The expected values are from the British growth assessment standards of March 2026: correct a baby born
 * before 37 weeks, from two weeks after term, until 1 year (born at 32 to 36 weeks) or 2 years (earlier).
 * Term is 40 weeks, 280 days, so 37 weeks is 21 days early and 32 weeks is 56.
 */
class BornEarlyTest {
    private val due = LocalDate.of(2026, 6, 1)

    private fun early(days: Int) = BornEarly(due.minusDays(days.toLong()), due)

    @ParameterizedTest
    @CsvSource(
        "-1, false",
        "0, false",
        "21, false", // 37 weeks and 0 days
        "22, true", // 36 weeks and 6 days
        "140, true",
        "141, false", // a slip: no baby is born before 20 weeks
    )
    fun `only a baby born before 37 weeks is counted from the due date`(
        days: Int,
        corrected: Boolean,
    ) = assertEquals(corrected, early(days).corrected)

    @ParameterizedTest
    @CsvSource("22, 2027-06-01", "56, 2027-06-01", "57, 2028-06-01", "140, 2028-06-01")
    fun `counting from the due date lasts one year, or two for a baby born before 32 weeks`(
        days: Int,
        until: LocalDate,
    ) = assertEquals(until, early(days).until)

    /** Weekly points whose value is the age they were published for. */
    private val published = GrowthCurve(50, (0..1000 step 7).map { GrowthPoint(it, it) })

    @Test
    fun `the curves start two weeks after the due date and count from birth again after a year`() {
        val moved = early(35).curve(published)
        assertEquals(50, moved.percentile)
        // 35 days early: the baby is 49 days old two weeks after the due date.
        assertEquals(GrowthPoint(49, 14), moved.points.first())
        // One year after the due date the baby is 400 days old, and the curve still counts 35 days less.
        val (counted, fromBirth) = moved.points.partition { it.ageDays <= 400 }
        assertEquals(setOf(35), counted.map { it.ageDays - it.value }.toSet())
        assertEquals(399, counted.last().ageDays)
        assertEquals(setOf(0), fromBirth.map { it.ageDays - it.value }.toSet())
        assertEquals(406, fromBirth.first().ageDays)
    }

    @Test
    fun `the last day of counting from the due date is its anniversary`() {
        // 36 days early: the anniversary is day 401, which is published day 365.
        val daily = GrowthCurve(50, (0..1000).map { GrowthPoint(it, it) })
        val moved = early(36).curve(daily).points
        assertEquals(GrowthPoint(401, 365), moved.last { it.ageDays != it.value })
        assertEquals(GrowthPoint(402, 402), moved.first { it.ageDays == it.value })
    }

    @Test
    fun `an age counts from the due date until its anniversary, then from birth again`() {
        val baby = early(35)
        assertEquals(due, baby.ageFrom(LocalDate.of(2026, 4, 1)))
        assertEquals(due, baby.ageFrom(LocalDate.of(2027, 6, 1)))
        assertEquals(baby.born, baby.ageFrom(LocalDate.of(2027, 6, 2)))
        assertEquals(early(21).born, early(21).ageFrom(due))
        assertEquals(early(-1).born, early(-1).ageFrom(due))
    }

    @Test
    fun `the curves stay as published for a baby born at 37 weeks or later`() {
        assertEquals(published, early(21).curve(published))
    }

    @Test
    fun `how early is said in weeks and days`() {
        assertEquals("5 weeks and 4 days early, at 34 weeks and 3 days", early(39).text)
        assertEquals("1 week and 1 day early, at 38 weeks and 6 days", early(8).text)
        assertEquals("4 weeks early, at 36 weeks", early(28).text)
        assertEquals("3 days early, at 39 weeks and 4 days", early(3).text)
    }

    @Test
    fun `a due date has to be after the birth, and not by more than 20 weeks`() {
        assertNull(early(1).problem)
        assertNull(early(140).problem)
        val before = "The due date is not after the birth date. Leave it out for a baby who was not early."
        assertEquals(before, early(0).problem)
        assertEquals("That is more than 20 weeks early. Check both dates.", early(141).problem)
    }

    @Test
    fun `the note says until when the curves count from the due date, and that nobody checked it`() {
        assertEquals(
            "Born 5 weeks and 4 days early, at 34 weeks and 3 days. The growth curves start two weeks after the " +
                "due date and count from it until 01-06-2027, then from birth again.",
            early(39).effect,
        )
        assertEquals(
            "Born 3 weeks early, at 37 weeks. The growth curves stay as they are: they change only for a baby " +
                "born before 37 weeks.",
            early(21).effect,
        )
        assertEquals(
            "This follows published guidance for growth charts. No health professional has checked it for this app, " +
                "and your baby's doctor may count differently. Ask them if you are unsure.",
            EARLY_CAVEAT,
        )
    }

    @Test
    fun `curves that begin after the end of the chart are left out`() {
        val curves = listOf(published, early(35).curve(published))
        assertEquals(listOf(published.until(30.0)), curves.within(30.0))
        assertEquals(2, curves.within(50.0).size)
        assertFalse(curves.within(49.0).size == 2)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the due date is saved on the family's own baby, and can be taken out`() =
        runTest {
            val saved = mutableListOf<Pair<String, String?>>()
            val family =
                object : LogContext {
                    override val familyId = "fam"
                    override val childId = "child"
                    override val authorId = "alex"

                    override fun nameOf(userId: String) = userId
                }
            val date = DueDate(MutableStateFlow(family), backgroundScope) { child, day -> saved += child to day }
            date.choose(due)
            date.choose(null)
            testScheduler.runCurrent()
            advanceUntilIdle()
            assertEquals(listOf("child" to "2026-06-01", "child" to null), saved)
        }
}
