package com.alezenonos.nestbaby.printing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A page of 1000 by 1400 with a margin of 60, close to A4's shape; its words get lines of 50. */
class PagePlanTest {
    private val paper = Paper(1000f, 1400f, 60f)
    private val tall = 3f / 4
    private val wide = 4f / 3

    private fun plan(
        photos: List<Float>,
        lines: Int = 5,
        festive: Boolean = false,
        on: Paper = paper,
    ) = planPages(on, photos, festive) { List(lines) { 50f } }

    private fun assertInside(
        page: PlannedPage,
        on: Paper = paper,
    ) = (page.photos + listOfNotNull(page.band, page.panel)).forEach {
        assertTrue(it.left >= on.margin - 0.5f, "$it starts in the margin")
        assertTrue(it.top >= on.margin - 0.5f, "$it starts in the margin")
        assertTrue(it.right <= on.width - on.margin + 0.5f, "$it ends in the margin")
        assertTrue(it.bottom <= on.height - on.margin + 0.5f, "$it ends in the margin")
    }

    private fun assertShape(
        shape: Float,
        box: Box,
    ) = assertEquals(shape, box.width / box.height, 0.001f)

    @Test
    fun `a tall photo keeps its shape and leaves room for the words`() {
        val page = plan(listOf(tall)).single()

        assertShape(tall, page.photos.single())
        assertInside(page)
        assertEquals(0..4, page.lines)
        assertTrue(page.wordsTop > page.photos.single().bottom)
        assertTrue(page.wordsTop + 5 * 50 <= 1340)
    }

    @Test
    fun `a photo is centred across the page`() {
        listOf(tall, wide).forEach { shape ->
            val photo = plan(listOf(shape)).single().photos.single()

            assertEquals(1000 - photo.right, photo.left, 0.5f)
        }
    }

    @Test
    fun `a wide photo reaches both margins`() {
        val photo = plan(listOf(wide)).single().photos.single()

        assertEquals(60f, photo.left, 0.5f)
        assertEquals(940f, photo.right, 0.5f)
        assertShape(wide, photo)
    }

    @Test
    fun `the festive touch is right above the photo, never on it`() {
        val page = plan(listOf(tall), festive = true).single()
        val band = assertNotNull(page.band).let { page.band!! }

        assertEquals(page.photos.single().top, band.bottom, 0.5f)
        assertEquals(page.photos.single().width, band.width, 0.5f)
        assertShape(328f / 44, band)
        assertInside(page)
    }

    @Test
    fun `without a festive touch there is no band`() {
        assertNull(plan(listOf(tall)).single().band)
    }

    @Test
    fun `other photos stand whole in a row under the first`() {
        val (first, second, third) = plan(listOf(tall, wide, tall)).single().photos

        assertShape(tall, first)
        assertShape(wide, second)
        assertShape(tall, third)
        assertTrue(second.top > first.bottom)
        assertEquals(second.top, third.top, 0.5f)
        assertEquals(second.height, third.height, 0.5f)
        assertTrue(third.left > second.right)
    }

    @Test
    fun `three photos and a festive touch stay inside the margins on every paper`() {
        val papers =
            listOf(
                paper,
                Paper(1400f, 1000f, 60f),
                Paper(1000f, 1500f, 60f),
                Paper(1000f, 1000f, 60f),
                Paper(1000f, 3000f, 60f),
            )
        val shapes = listOf(0.3f, tall, 1f, wide, 3f)
        papers.forEach { on ->
            shapes.forEach { shape ->
                val pages = plan(listOf(shape, wide, tall), festive = true, on = on)

                assertInside(pages.first(), on)
                assertEquals((0..4).toList(), pages.flatMap { it.lines })
            }
        }
    }

    @Test
    fun `a narrow photo does not squeeze the words`() {
        val page = plan(listOf(0.3f)).single()

        assertTrue(page.wordsWidth >= 500f)
    }

    @Test
    fun `a photo gives way a little to keep the memory on one page`() {
        // Sideways, 880 of room: 8 lines of 50 leave 450 for the photo after the gap, less than its usual 600.
        val sideways = Paper(1400f, 1000f, 60f)
        val roomy = plan(listOf(tall), lines = 2, on = sideways).single().photos.single()
        val page = plan(listOf(tall), lines = 8, on = sideways).single()

        assertEquals(600f, roomy.height, 0.5f)
        assertTrue(page.photos.single().height in 360f..450f)
        assertShape(tall, page.photos.single())
        assertInside(page, sideways)
    }

    @Test
    fun `a photo keeps its size when giving way would not be enough`() {
        val first = plan(listOf(tall), lines = 60).first().photos.single()

        assertEquals(840f, first.height, 0.5f)
    }

    @Test
    fun `a long note carries on, every line once and none in the margin`() {
        val pages = plan(listOf(tall), lines = 60)

        assertTrue(pages.size > 1)
        assertEquals((0..59).toList(), pages.flatMap { it.lines })
        pages.forEach { page -> assertTrue(page.wordsTop + page.lines.count() * 50 <= 1340.5f) }
        pages.drop(1).forEach {
            assertEquals(emptyList<Box>(), it.photos)
            assertNull(it.band)
            assertEquals(60f, it.wordsTop)
        }
        // A full page of 1280 holds 25 lines of 50, so the last page is the only one not full.
        assertTrue(pages.drop(1).dropLast(1).all { it.lines.count() == 25 })
    }

    @Test
    fun `words alone stand on a panel in the middle`() {
        val page = plan(emptyList()).single()
        val panel = page.panel!!

        assertEquals(1000 - panel.right, panel.left, 0.5f)
        assertEquals(1400 - panel.bottom, panel.top, 0.5f)
        assertTrue(page.wordsTop > panel.top)
        assertTrue(page.wordsTop + 5 * 50 < panel.bottom)
        assertTrue(page.wordsLeft > panel.left)
        assertTrue(page.wordsLeft + page.wordsWidth < panel.right)
    }

    @Test
    fun `words alone with a festive touch have it along the top of the panel`() {
        val page = plan(emptyList(), festive = true).single()
        val (panel, band) = page.panel!! to page.band!!

        assertEquals(panel.top, band.top, 0.5f)
        assertEquals(panel.width, band.width, 0.5f)
        assertTrue(page.wordsTop > band.bottom)
        assertTrue(page.wordsTop + 5 * 50 < panel.bottom)
    }

    @Test
    fun `a long note without a photo has no panel and carries on`() {
        val pages = plan(emptyList(), lines = 60, festive = true)

        assertTrue(pages.all { it.panel == null })
        assertNotNull(pages.first().band)
        assertInside(pages.first())
        assertEquals((0..59).toList(), pages.flatMap { it.lines })
    }

    @Test
    fun `a line taller than a page still prints`() {
        val pages = planPages(paper, emptyList(), false) { listOf(50f, 5000f, 50f) }

        assertEquals((0..2).toList(), pages.flatMap { it.lines })
    }

    @Test
    fun `paper is drawn at 300 dots an inch up to A4`() {
        // Paper sizes come in thousandths of an inch.
        assertEquals(PageSize(2481, 3507), pageSize(8_270, 11_690))
        assertEquals(PageSize(1181, 1772), pageSize(3_937, 5_906))
    }

    @Test
    fun `larger paper is drawn no larger than A4`() {
        val a3 = pageSize(11_690, 16_540)

        assertEquals(3508, a3.height)
        assertEquals(11_690f / 16_540, a3.width.toFloat() / a3.height, 0.001f)
        assertEquals(3508, pageSize(16_540, 11_690).width)
    }

    @Test
    fun `the margin is the printer's when it needs more`() {
        // 6% of the shorter side, or what the printer cannot reach.
        assertEquals(60f, paperOf(PageSize(1000, 1400), unprintable = 0f).margin, 0.01f)
        assertEquals(90f, paperOf(PageSize(1000, 1400), unprintable = 90f).margin, 0.01f)
        assertEquals(60f, paperOf(PageSize(1400, 1000), unprintable = 0f).margin, 0.01f)
    }
}
