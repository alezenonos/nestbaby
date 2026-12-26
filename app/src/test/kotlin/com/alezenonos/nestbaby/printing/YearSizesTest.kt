package com.alezenonos.nestbaby.printing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Design (2026-12-25-first-year-page-design.md): the page of the first year in any size a studio prints. */
class YearSizesTest {
    private val usual = "One page, at 300 dots an inch, as studios ask."

    private fun small(points: Int) =
        "$usual The smallest words will be about $points points high, which is hard to read. On A4 they are 10."

    @Test
    fun `it warns when the smallest words get hard to read`() {
        // The smallest are 10 points on A4, and shrink with the page: 148, 100 and 200 mm of 210 by 297.
        assertEquals(usual, yearStudioText(StudioSize.A4))
        assertEquals(usual, yearStudioText(StudioSize.A3))
        assertEquals(usual, yearStudioText(StudioSize.LARGE_SQUARE))
        assertEquals(small(7), yearStudioText(StudioSize.A5))
        assertEquals(small(5), yearStudioText(StudioSize.CARD))
        assertEquals(small(7), yearStudioText(StudioSize.SQUARE))
    }

    @Test
    fun `eight points can be read`() {
        // The smallest are 17 of the page's 1000 across: 8.05 points on 167 mm, 7.7 on 160.
        assertEquals(usual, yearStudioText(StudioSize.other("16.7", "29.7")))
        assertEquals(small(8), yearStudioText(StudioSize.other("16", "29.7")))
    }

    @Test
    fun `a poster has fewer dots an inch, and nothing is said before a size is typed`() {
        val poster = "One page, at 145 dots an inch, for paper seen from further away."
        assertEquals(poster, yearStudioText(StudioSize.other("60", "90")))
        assertEquals("One page.", yearStudioText(null))
    }

    @Test
    fun `the small copy of a photo fills its place up to A4`() {
        // On A4 the photo is at most 7 cm across.
        listOf(StudioSize.CARD, StudioSize.A5, StudioSize.SQUARE, StudioSize.A4).forEach {
            assertTrue(smallPhotoFillsYear(it), it.label)
        }
        listOf(StudioSize.A3, StudioSize.other("40", "40")!!, StudioSize.other("60", "90")!!).forEach {
            assertFalse(smallPhotoFillsYear(it), it.label)
        }
    }
}
