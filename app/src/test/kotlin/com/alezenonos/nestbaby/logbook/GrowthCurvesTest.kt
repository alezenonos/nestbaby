package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.File

class GrowthCurvesTest {
    /** The file the app ships. */
    private val table = GrowthTable(File("src/main/res/raw/growth_standard.csv").readText())

    /** The published tables at birth: the 3rd, 50th and 97th percentiles, in g and mm. */
    @ParameterizedTest
    @CsvSource(
        "GIRL, WEIGHT, 2440 3232 4166",
        "BOY, WEIGHT, 2507 3346 4350",
        "GIRL, LENGTH, 456 491 527",
        "BOY, LENGTH, 463 499 534",
        "GIRL, HEAD, 317 339 361",
        "BOY, HEAD, 321 345 369",
    )
    fun `the curves start at the published values for a newborn`(
        sex: Sex,
        measure: GrowthMeasure,
        values: String,
    ) {
        val birth = table.curves(sex, measure).associate { it.percentile to it.points.first().value }
        assertEquals(values, listOf(3, 50, 97).joinToString(" ") { "${birth[it]}" })
    }

    /** The published tables at 12 months: girls 8.9 kg and 74.0 cm, boys 9.6 kg and 75.7 cm in the middle. */
    @ParameterizedTest
    @CsvSource("GIRL, WEIGHT, 8900, 50", "BOY, WEIGHT, 9600, 50", "GIRL, LENGTH, 740, 1", "BOY, LENGTH, 757, 1")
    fun `the middle curve passes the published value at twelve months`(
        sex: Sex,
        measure: GrowthMeasure,
        published: Int,
        rounding: Int,
    ) {
        val middle = table.curves(sex, measure).single { it.percentile == 50 }
        val near = middle.points.first { it.ageDays == 364 }.value
        assertTrue(near in published - rounding..published + rounding, "$near")
    }

    @Test
    fun `there are five curves for each measure, in order and never crossing, from birth to five years`() {
        Sex.entries.forEach { sex ->
            GrowthMeasure.entries.forEach { measure ->
                val curves = table.curves(sex, measure)
                assertEquals(listOf(3, 15, 50, 85, 97), curves.map { it.percentile })
                curves.forEach { assertEquals(0 to 1856, it.points.first().ageDays to it.points.last().ageDays) }
                curves.zipWithNext { lower, upper ->
                    lower.points.zip(upper.points) { a, b -> assertTrue(a.value < b.value, "$sex $measure $a $b") }
                }
            }
        }
    }

    @Test
    fun `a curve is cut at the first point that reaches the end of the chart`() {
        val curve = GrowthCurve(50, listOf(0, 7, 14, 21).map { GrowthPoint(it, 100 + it) })
        assertEquals(listOf(0), curve.until(0.0).points.map { it.ageDays })
        assertEquals(listOf(0, 7, 14), curve.until(14.0).points.map { it.ageDays })
        assertEquals(listOf(0, 7, 14, 21), curve.until(14.5).points.map { it.ageDays })
        assertEquals(listOf(0, 7, 14, 21), curve.until(900.0).points.map { it.ageDays })
    }

    @Test
    fun `which curves to draw is kept as a word, and anything else is no answer`() {
        assertEquals(Sex.GIRL, Sex.of("girl"))
        assertEquals(Sex.BOY, Sex.of("boy"))
        assertNull(Sex.of(null))
        assertNull(Sex.of("other"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the answer is saved on the family's own baby, and can be taken back`() =
        runTest {
            val saved = mutableListOf<Pair<String, String?>>()
            val family =
                object : LogContext {
                    override val familyId = "fam"
                    override val childId = "child"
                    override val authorId = "alex"

                    override fun nameOf(userId: String) = userId
                }
            val curves = CurveChoice(MutableStateFlow(family), backgroundScope) { child, sex -> saved += child to sex }
            curves.choose(Sex.GIRL)
            curves.choose(null)
            testScheduler.runCurrent()
            advanceUntilIdle()
            assertEquals(listOf("child" to "girl", "child" to null), saved)
        }
}
