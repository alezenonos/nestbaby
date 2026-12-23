package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate
import java.time.LocalDateTime

/** Expected values come from the growth design (docs/superpowers/specs/2026-12-21-growth-design.md). */
class GrowthTest {
    private val at = LocalDateTime.of(2026, 12, 18, 10, 30)
    private val born = LocalDate.of(2026, 10, 16)

    @ParameterizedTest
    @CsvSource("5.2, 5200", "'5,24', 5240", "' 4.305 ', 4305", "12, 12000", "0.3, 300", "40, 40000")
    fun `a weight typed in kilograms is kept to the gram`(
        typed: String,
        grams: Int,
    ) = assertEquals(grams, GrowthMeasure.WEIGHT.parse(typed))

    @ParameterizedTest
    @CsvSource("''", "5.2 kg", "-5", "5.2055", "5200", "0", "0.299", "40.001", "5.", "1.2.3")
    fun `an unreadable or unlikely weight is refused`(typed: String) = assertNull(GrowthMeasure.WEIGHT.parse(typed))

    @ParameterizedTest
    @CsvSource("58, 580", "'58,5', 585", "20, 200", "130, 1300")
    fun `a length typed in centimetres is kept to the millimetre`(
        typed: String,
        millimetres: Int,
    ) = assertEquals(millimetres, GrowthMeasure.LENGTH.parse(typed))

    @ParameterizedTest
    @CsvSource("19.9", "130.1", "58.25", "580")
    fun `a length too fine or out of range is refused`(typed: String) = assertNull(GrowthMeasure.LENGTH.parse(typed))

    @ParameterizedTest
    @CsvSource("15, 150", "38.5, 385", "60, 600")
    fun `a head size is kept to the millimetre`(
        typed: String,
        millimetres: Int,
    ) = assertEquals(millimetres, GrowthMeasure.HEAD.parse(typed))

    @ParameterizedTest
    @CsvSource("14.9", "60.1")
    fun `a head size out of range is refused`(typed: String) = assertNull(GrowthMeasure.HEAD.parse(typed))

    @Test
    fun `measurements read with their unit and at least one decimal`() {
        assertEquals("5.24 kg", GrowthMeasure.WEIGHT.text(5240))
        assertEquals("5.0 kg", GrowthMeasure.WEIGHT.text(5000))
        assertEquals("4.305 kg", GrowthMeasure.WEIGHT.text(4305))
        assertEquals("58.0 cm", GrowthMeasure.LENGTH.text(580))
        assertEquals("38.5 cm", GrowthMeasure.HEAD.text(385))
    }

    @Test
    fun `what a form opens with parses back to the same measurement`() {
        assertEquals("4.305", GrowthMeasure.WEIGHT.number(4305))
        assertEquals(4305, GrowthMeasure.WEIGHT.parse(GrowthMeasure.WEIGHT.number(4305)))
    }

    @Test
    fun `an entry shows only what was measured`() {
        assertEquals("Growth", Entry.Growth(at, YOU, grams = 5200).title)
        assertEquals("5.2 kg", Entry.Growth(at, YOU, grams = 5200).detail)
        val all = Entry.Growth(at, YOU, grams = 5200, lengthMm = 580, headMm = 385)
        assertEquals("5.2 kg · 58.0 cm · head 38.5 cm", all.detail)
        assertEquals("head 38.5 cm", Entry.Growth(at, YOU, headMm = 385).detail)
        assertEquals(Category.HEALTH, all.category)
    }

    @Test
    fun `an entry gives each measure its own value`() {
        val entry = Entry.Growth(at, YOU, grams = 5200, lengthMm = 580)
        assertEquals(5200, GrowthMeasure.WEIGHT.of(entry))
        assertEquals(580, GrowthMeasure.LENGTH.of(entry))
        assertNull(GrowthMeasure.HEAD.of(entry))
    }

    private val book =
        Logbook(
            listOf(
                Entry.Growth(at, YOU, grams = 5200, lengthMm = 580),
                Entry.Growth(at.minusDays(30), "Sam", grams = 4300),
                Entry.Temperature(at, YOU, 370),
            ),
        )

    @Test
    fun `a measure's points are oldest first, placed by age in days`() {
        val points = book.growthPoints(GrowthMeasure.WEIGHT, born)
        assertEquals(listOf(GrowthPoint(33, 4300), GrowthPoint(63, 5200)), points)
        assertEquals(listOf(GrowthPoint(63, 580)), book.growthPoints(GrowthMeasure.LENGTH, born))
        assertTrue(book.growthPoints(GrowthMeasure.HEAD, born).isEmpty())
    }

    @Test
    fun `a measurement dated before birth is left off the chart`() {
        val early = Logbook(listOf(Entry.Growth(born.minusDays(1).atTime(9, 0), YOU, grams = 3000)))
        assertTrue(early.growthPoints(GrowthMeasure.WEIGHT, born).isEmpty())
        val birthDay = Logbook(listOf(Entry.Growth(born.atTime(9, 0), YOU, grams = 3000)))
        assertEquals(listOf(GrowthPoint(0, 3000)), birthDay.growthPoints(GrowthMeasure.WEIGHT, born))
    }

    @Test
    fun `the latest line takes the newest of each measure`() {
        assertEquals("5.2 kg · 58.0 cm", book.latestGrowth())
        val later = book.add(Entry.Growth(at.plusDays(1), YOU, headMm = 390))
        assertEquals("5.2 kg · 58.0 cm · head 39.0 cm", later.latestGrowth())
        assertNull(Logbook(listOf(Entry.Temperature(at, YOU, 370))).latestGrowth())
    }

    // 1, 2 or 5 times a power of ten, no finer than the measure's own step, at most five of them, around every value.
    @Test
    fun `the value axis has round steps that hold every point`() {
        assertEquals(listOf(4200, 4400, 4600, 4800, 5000, 5200), axisSteps(4300, 5200, 100))
        assertEquals(listOf(0, 2000, 4000, 6000, 8000, 10000), axisSteps(100, 9900, 100))
        assertEquals(listOf(570, 580, 590), axisSteps(575, 582, 10))
    }

    @Test
    fun `a single value sits between two steps`() {
        assertEquals(listOf(570, 580, 590), axisSteps(580, 580, 10))
    }

    @Test
    fun `the age axis counts months in steps that fit a phone`() {
        assertEquals(listOf(0, 1), ageAxisMonths(0))
        assertEquals(listOf(0, 1, 2, 3), ageAxisMonths(63))
        assertEquals(listOf(0, 2, 4, 6, 8), ageAxisMonths(220))
        assertEquals(listOf(0, 3, 6, 9, 12, 15), ageAxisMonths(400))
        assertEquals(listOf(0, 6, 12, 18, 24, 30), ageAxisMonths(800))
        assertEquals(listOf(0, 12, 24, 36, 48, 60), ageAxisMonths(1700))
        assertEquals(listOf(0, 24, 48, 72), ageAxisMonths(2000))
    }

    // Issue 106: a weight with too many decimals was answered with the range, which was not the problem.
    @Test
    fun `what is wrong with a typed measurement is said`() {
        assertNull(GrowthMeasure.WEIGHT.problem("7.85"))
        assertNull(GrowthMeasure.WEIGHT.problem(" "), "nothing typed yet")
        assertEquals("Use at most 3 decimals", GrowthMeasure.WEIGHT.problem("7.8567"))
        assertEquals("Use at most 1 decimal", GrowthMeasure.LENGTH.problem("58,25"))
        assertEquals("Enter kg from 0.3 to 40.0", GrowthMeasure.WEIGHT.problem("7856"))
        assertEquals("Enter kg from 0.3 to 40.0", GrowthMeasure.WEIGHT.problem("7856.1234"))
        assertEquals("Enter cm from 15.0 to 60.0", GrowthMeasure.HEAD.problem("abc"))
    }
}
