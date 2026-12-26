package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.logbook.GrowthMeasure
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.math.ceil

/**
 * Design (2026-12-25-first-year-page-design.md): where everything on the page goes. The expected places are worked out
 * by hand from the sizes in the layout, for type whose every letter is half as wide as it is high.
 */
class YearPlanTest {
    private val ruler: Ruler = { text, type, width ->
        val across = text.length * type.size / 2
        val lines = maxOf(1, ceil(across / width).toInt())
        Measured(lines * type.size, minOf(across, width), type.size * 0.8f, lines)
    }

    private val growth =
        listOf(
            Grown(GrowthMeasure.WEIGHT, "3.2 kg", "10.46 kg", "At birth to 28 November 2026"),
            Grown(GrowthMeasure.LENGTH, null, "75.0 cm", "28 November 2026"),
            Grown(GrowthMeasure.HEAD, null, "45.5 cm", "28 November 2026"),
        )
    private val totals =
        listOf(
            YearTotal("90", "feeds", YearAbout.FEEDS),
            YearTotal("80", "nappies", YearAbout.NAPPIES),
            YearTotal("7", "litres", YearAbout.FEEDS),
            YearTotal("60", "hours", YearAbout.FEEDS),
            YearTotal("5", "a label that takes two lines", YearAbout.NIGHTS),
            YearTotal("Over 40", "foods", YearAbout.FOODS),
        )
    private val none = List(12) { emptyMap<FeedKind, Int>() }
    private val months =
        List(12) {
            when (it) {
                0 -> mapOf(FeedKind.BREASTFEEDS to 4, FeedKind.BOTTLES to 3, FeedKind.MEALS to 2)
                11 -> mapOf(FeedKind.BOTTLES to 10)
                else -> emptyMap()
            }
        }
    private val full = FirstYear(LocalDate.of(2025, 12, 14), growth, totals, months, "Counted.")
    private val bare = full.copy(growth = emptyList(), months = none)

    private fun plan(
        year: FirstYear = full,
        shape: Float? = 0.75f,
        name: String = "Mia",
    ) = planYear(year, name, shape, ruler)

    private fun YearPlan.word(text: String) = words.single { it.text == text }

    private fun YearPlan.of(colour: YearColour) = blocks.filter { it.colour == colour }.map { it.box }

    private fun YearPlan.bars(colour: YearColour) = blocks.filter { it.flatBelow && it.colour == colour }.map { it.box }

    private fun assertAt(
        left: Double,
        top: Double,
        words: Words,
    ) {
        assertEquals(left, words.left.toDouble(), NEAR, "left of ${words.text}")
        assertEquals(top, words.top.toDouble(), NEAR, "top of ${words.text}")
    }

    private fun assertBox(
        expected: List<Double>,
        box: Box?,
    ) = listOf(box!!.left, box.top, box.width, box.height).zip(expected).forEach { (is_, should) ->
        assertEquals(should, is_.toDouble(), NEAR, "$expected but $box")
    }

    @Test
    fun `the parts fill the page from the top margin to the bottom one, equally far apart`() {
        val plan = plan()

        assertBox(listOf(150.0, 60.0, 700.0, 94.0), plan.flags)
        assertAt(90.0, 154.0, plan.word("Mia's first year"))
        assertAt(90.0, 232.0, plan.word("14 December 2025 to 13 December 2026"))
        assertBox(listOf(90.0, 296.25, 225.0, 300.0), plan.photo)
        assertAt(90.0, 908.75, plan.word("Feeds month by month"))
        // It ends 60 above the edge of a sheet 1414 long.
        assertAt(90.0, 1337.0, plan.word("Counted."))
        assertEquals(17f, plan.word("Counted.").type.size)
    }

    @Test
    fun `the parts that print finer hold all words, and leave the photo out`() {
        val (top, beside, under) = plan().parts

        assertBox(listOf(82.0, 52.0, 836.0, 211.0), top)
        assertBox(listOf(357.0, 315.25, 561.0, 262.0), beside)
        assertBox(listOf(82.0, 629.5, 836.0, 732.5), under)
    }

    @Test
    fun `the chart gives way when the rest needs more room, and then the gaps do`() {
        fun floor(letters: Int): Words {
            val counted = "x".repeat(letters)
            return plan(full.copy(counted = counted)).word(counted)
        }

        // Five lines at the bottom leave 245 for the bars, with 28 between the parts.
        assertAt(90.0, 1269.0, floor(400))
        // Thirteen leave the least there is, 150, with 17.75 between the parts.
        assertAt(90.0, 1133.0, floor(1200))
        val tight = plan(full.copy(counted = "x".repeat(1200)))
        assertEquals(150.0, tight.of(YearColour.BOTTLES).maxOf { it.height }.toDouble(), NEAR)
        assertAt(90.0, 837.75 + 0.5, tight.word("Feeds month by month"))
    }

    @Test
    fun `a page with little on it closes up a little above the middle`() {
        val plan = plan(bare.copy(totals = totals.take(1)), shape = null)

        assertBox(listOf(150.0, 398.4, 700.0, 94.0), plan.flags)
        assertBox(listOf(369.333, 663.4, 261.333, 96.0), plan.blocks.single().box)
        assertAt(90.0, 829.4, plan.word("Counted."))
        assertNull(plan.photo)
        assertEquals(2, plan.parts.size)
    }

    @Test
    fun `what was measured stands beside the photo, on one line whatever its size`() {
        val plan = plan()

        assertAt(365.0, 323.25, plan.word("Weight"))
        assertAt(438.0, 325.65, plan.word("At birth to 28 November 2026"))
        assertAt(365.0, 356.05, plan.word("3.2 kg"))
        assertAt(480.0, 367.25, plan.word("to"))
        assertAt(513.0, 343.25, plan.word("10.46 kg"))
        assertAt(365.0, 411.25, plan.word("Height"))
        assertAt(365.0, 431.25, plan.word("75.0 cm"))
        assertAt(365.0, 499.25, plan.word("Head size"))
    }

    @Test
    fun `a wide photo is whole and in the middle beside the measurements`() {
        val wide = plan(shape = 2f).photo!!
        assertBox(listOf(90.0, wide.top.toDouble(), 340.0, 170.0), wide)
        val beside = plan(shape = 2f).word("Weight")
        assertEquals(480.0, beside.left.toDouble(), NEAR)
        // The measurements take 246, the photo 170 of that: 38 above it and below.
        assertEquals(38.0, (wide.top - beside.top).toDouble(), NEAR)
    }

    @Test
    fun `a photo without measurements, and measurements without a photo, are in the middle`() {
        val photo = plan(bare).photo!!
        assertEquals(387.5, photo.left.toDouble(), NEAR)
        assertEquals(2, plan(bare).parts.size)

        val alone = plan(shape = null)
        assertNull(alone.photo)
        assertEquals(280.0, alone.word("Weight").left.toDouble(), NEAR)
    }

    @Test
    fun `the numbers are in rows of three, as high as the tallest of the row`() {
        val plan = plan()

        val (first, litres, hours) = plan.of(YearColour.FEEDS)
        assertBox(listOf(90.0, 637.5, 261.333, 96.0), first)
        assertBox(listOf(648.667, 637.5, 261.333, 96.0), litres)
        assertBox(listOf(90.0, 751.5, 261.333, 116.0), hours)
        assertBox(listOf(369.333, 637.5, 261.333, 96.0), plan.of(YearColour.NAPPIES).single())
        assertBox(listOf(369.333, 751.5, 261.333, 116.0), plan.of(YearColour.NIGHTS).single())
        assertBox(listOf(648.667, 751.5, 261.333, 116.0), plan.of(YearColour.FOODS).single())
        assertAt(391.333, 651.5, plan.word("80"))
        assertAt(391.333, 699.5, plan.word("nappies"))
        assertEquals(YearColour.NAPPIES, plan.word("80").type.colour)
        assertTrue(plan.blocks.filter { it.colour == YearColour.FEEDS }.all { it.round == 24f && !it.flatBelow })
    }

    @Test
    fun `four numbers go two by two, and a row that is not full is in the middle`() {
        fun lefts(count: Int): List<Double> {
            val plan = plan(bare.copy(totals = List(count) { totals[0] }), shape = null)
            return plan.blocks.map { it.box.left.toDouble() }
        }

        val two = listOf(229.667, 509.0)
        val three = listOf(90.0, 369.333, 648.667)
        assertEquals(4, lefts(4).size)
        (two + two).zip(lefts(4)).forEach { (should, left) -> assertEquals(should, left, NEAR) }
        (three + two).zip(lefts(5)).forEach { (should, left) -> assertEquals(should, left, NEAR) }
    }

    @Test
    fun `each kind of feed stands on the one before, and only the top is round`() {
        val plan = plan()

        assertBox(listOf(138.0, 1152.25, 49.0, 104.0), plan.bars(YearColour.BREASTFEEDS).single())
        val (first, last) = plan.bars(YearColour.BOTTLES)
        assertBox(listOf(138.0, 1074.25, 49.0, 75.5), first)
        assertBox(listOf(853.0, 996.25, 49.0, 260.0), last)
        assertBox(listOf(138.0, 1022.25, 49.0, 49.5), plan.bars(YearColour.MEALS).single())
        val bars = plan.blocks.filter { it.flatBelow }
        assertEquals(listOf(0f, 0f, 5f, 5f), bars.map { it.round })
    }

    @Test
    fun `a kind with very few feeds still shows`() {
        val few = List(12) { if (it == 0) mapOf(FeedKind.BOTTLES to 1_000) else emptyMap() }.toMutableList()
        few[1] = mapOf(FeedKind.BREASTFEEDS to 1, FeedKind.MEALS to 1)
        val plan = plan(full.copy(months = few))

        assertBox(listOf(203.0, 1254.75, 49.0, 1.5), plan.bars(YearColour.BREASTFEEDS).single())
        assertBox(listOf(203.0, 1250.75, 49.0, 1.5), plan.bars(YearColour.MEALS).single())
    }

    @Test
    fun `lines across the chart have their number over them, and the months stand under their bars`() {
        val plan = plan()

        val lines = plan.of(YearColour.LINE)
        assertEquals(5, lines.size)
        assertBox(listOf(90.0, 1204.25, 820.0, 1.5), lines.first())
        assertBox(listOf(90.0, 996.25, 820.0, 1.5), lines.last())
        assertBox(listOf(90.0, 1256.25, 820.0, 1.5), plan.of(YearColour.MUTED).single())
        assertAt(90.0, 1187.25, plan.words.first { it.text == "2" && it.width == 40f })
        assertEquals(0, plan.words.count { it.text == "0" })
        val months = plan.words.filter { it.width == 65f }
        assertEquals((1..12).map { "$it" }, months.map { it.text })
        assertAt(130.0, 1261.75, months.first())
        assertAt(845.0, 1261.75, months.last())
        assertAt(130.0, 1278.75, plan.word("Month of life"))
    }

    @Test
    fun `the key names the colours that are there`() {
        val plan = plan()
        val key = plan.blocks.filter { it.box.width == 17f }
        assertEquals(listOf(YearColour.BREASTFEEDS, YearColour.BOTTLES, YearColour.MEALS), key.map { it.colour })
        assertBox(listOf(90.0, 947.75, 17.0, 17.0), key[0].box)
        assertBox(listOf(249.5, 947.75, 17.0, 17.0), key[1].box)
        assertEquals(5f, key[0].round)
        assertAt(115.0, 946.75, plan.word("Breastfeeds"))
        assertAt(274.5, 946.75, plan.word("Bottles"))
        assertAt(396.0, 946.75, plan.word("Solid meals"))

        val bottles = plan(full.copy(months = none.drop(1) + mapOf(FeedKind.BOTTLES to 3)))
        assertEquals(0, bottles.words.count { it.text == "Breastfeeds" || it.text == "Solid meals" })
        assertAt(115.0, 946.75, bottles.word("Bottles"))
    }

    @Test
    fun `a year without feeds has no chart`() {
        val plan = plan(full.copy(months = none))

        assertEquals(6, plan.blocks.size)
        assertEquals(0, plan.words.count { it.text == "Feeds month by month" || it.text == "Month of life" })
    }

    @Test
    fun `a long name is made smaller until it fits, within reason`() {
        // 28 letters: 72 and 64.8 are too large, 58.32 takes 816 of the 820.
        assertEquals(58.32, titleSize("Alexandra-Marie"), NEAR)
        assertEquals(72.0, titleSize("Mia"), NEAR)
        assertEquals(22.594, titleSize("x".repeat(200)), NEAR)
    }

    private fun titleSize(name: String): Double =
        plan(name = name)
            .words
            .first()
            .type.size
            .toDouble()

    @Test
    fun `the sheet fits any paper, in its middle and inside its margin`() {
        val place = Box(10f, 20f, 30f, 40f)

        // As wide as the paper.
        assertBox(listOf(20.0, 126.0, 60.0, 80.0), place.onPaper(Paper(2000f, 3000f, 10f)))
        // Wide paper: its height decides.
        assertBox(listOf(510.0, 80.0, 30.0, 40.0), place.onPaper(Paper(2000f, 1534f, 120f)))
        // A wide margin that the printer cannot reach.
        assertBox(listOf(255.0, 1156.5, 15.0, 20.0), place.onPaper(Paper(1000f, 3000f, 295f)))
    }

    private companion object {
        const val NEAR = 0.02
    }
}
