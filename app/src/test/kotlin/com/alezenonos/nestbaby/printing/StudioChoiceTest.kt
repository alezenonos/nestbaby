package com.alezenonos.nestbaby.printing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Design (2026-12-25-print-studio-design.md): the sizes studios print, at 300 dots an inch. */
class StudioChoiceTest {
    @Test
    fun `every standard size has 300 dots an inch, the largest too`() {
        // Millimetres over 25.4, times 300.
        val expected =
            mapOf(
                StudioSize.CARD to (1181 to 1772),
                StudioSize.A5 to (1748 to 2480),
                StudioSize.A4 to (2480 to 3508),
                StudioSize.A3 to (3508 to 4961),
                StudioSize.SQUARE to (2362 to 2362),
                StudioSize.LARGE_SQUARE to (3543 to 3543),
            )
        assertEquals(StudioSize.STANDARD.toSet(), expected.keys)
        expected.forEach { (size, dots) ->
            assertEquals(dots.first.toDouble(), size.page.width.toDouble(), 1.0, "$size across")
            assertEquals(dots.second.toDouble(), size.page.height.toDouble(), 1.0, "$size down")
            assertEquals(300, size.sharpness)
        }
    }

    @Test
    fun `any other size is typed in centimetres`() {
        val inches = checkNotNull(StudioSize.other("20,3", "25.4"))
        assertEquals("20.3 × 25.4 cm", inches.label)
        // 8 by 10 inches at 300.
        assertEquals(2400.0, inches.page.width.toDouble(), 3.0)
        assertEquals(3000.0, inches.page.height.toDouble(), 1.0)
        assertEquals("30 × 20 cm", StudioSize.other("30.0", "20")?.label)
        assertEquals("10.2 × 15.2 cm", StudioSize.other("10.16", "15.24")?.label)
    }

    @Test
    fun `a page is from 5 cm to 150 cm on each side`() {
        assertEquals("5 × 150 cm", StudioSize.other("5", "150")?.label)
        listOf("", "4.9", "150.1", "wide", "-20", "0", "99999999999").forEach {
            assertNull(StudioSize.other(it, "20"), "$it across")
            assertNull(StudioSize.other("20", it), "$it down")
        }
    }

    @Test
    fun `large paper gets fewer dots an inch, so that no page takes more memory than A3`() {
        val a3 = 17_500_000L
        listOf("60" to "90", "90" to "60", "150" to "150", "5" to "150", "42.1" to "42.1").forEach { (across, down) ->
            val page = checkNotNull(StudioSize.other(across, down)).page
            assertTrue(page.width.toLong() * page.height <= a3 + 10_000, "$across × $down: $page")
            assertEquals(across.toDouble() / down.toDouble(), page.width.toDouble() / page.height, 0.001)
        }
        // The square root of 17.5 million dots over 23.62 by 35.43 inches.
        assertEquals(145, StudioSize.other("60", "90")?.sharpness)
    }

    @Test
    fun `it says how sharp the pages are`() {
        assertEquals("1 memory, one a page, at 300 dots an inch, as studios ask.", studioPagesText(1, StudioSize.A3))
        assertEquals("57 memories, one a page.", studioPagesText(57, null))
        assertEquals(
            "57 memories, one a page, at 145 dots an inch, for paper seen from further away. " +
                "Smaller photos may look soft at this size.",
            studioPagesText(57, StudioSize.other("60", "90")),
        )
    }

    @Test
    fun `3 mm is cut off, which is 118 thousandths of an inch`() = assertEquals(118, BLEED)

    @Test
    fun `files are named by their size, and pictures stay in order`() {
        assertEquals("nestbaby-memories-a4.pdf", studioFileName(StudioSize.A4))
        assertEquals("nestbaby-memories-large-square-007.jpg", studioFileName(StudioSize.LARGE_SQUARE, 7))
        assertEquals("nestbaby-memories-card-120.jpg", studioFileName(StudioSize.CARD, 120))
        val other = checkNotNull(StudioSize.other("20.3", "30"))
        assertEquals("nestbaby-memories-20.3x30cm.pdf", studioFileName(other))
    }

    @Test
    fun `the first year has a name of its own`() {
        assertEquals("nestbaby-first-year-a3.pdf", studioFileName(StudioSize.A3, what = PrintKind.FIRST_YEAR))
        assertEquals("nestbaby-first-year-a4", studioFolderName(StudioSize.A4, PrintKind.FIRST_YEAR))
    }

    @Test
    fun `it asks about photos that are missing or would print blurry`() {
        assertEquals("2 photos aren't on this phone. Save without them?", studioQuestion(2, 0))
        assertEquals("1 photo is here only as a small copy and will look blurry. Save anyway?", studioQuestion(0, 1))
        assertEquals(
            "3 photos are here only as small copies and will look blurry. " +
                "1 photo isn't on this phone. Save without it?",
            studioQuestion(1, 3),
        )
    }

    @Test
    fun `it says how many pages were saved`() {
        assertEquals("1 page saved", pagesSaved(1))
        assertEquals("57 pages saved", pagesSaved(57))
    }
}
