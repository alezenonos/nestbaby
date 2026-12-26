package com.alezenonos.nestbaby.printing

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream

/** The file against the PDF format (ISO 32000-1, sections 7.5 and 8.9). */
class PicturePdfTest {
    private val pictures = listOf(byteArrayOf(-1, -40, 1, 2, 3), byteArrayOf(-1, -40, 9))

    private fun whole(jpeg: ByteArray): PlacedPicture {
        val picture = PagePicture.photo(jpeg, PageSize(2481, 3507))
        return PlacedPicture(picture, Box(0f, 0f, 595.4f, 841.7f))
    }

    private fun file(): String {
        val out = ByteArrayOutputStream()
        val pdf = PicturePdf(out)
        pictures.forEach { pdf.page(595.4f, 841.7f, listOf(whole(it))) }
        pdf.finish()
        // Every byte as one character, so places in the text are places in the file.
        return out.toString(Charsets.ISO_8859_1)
    }

    @Test
    fun `it begins and ends as a PDF file`() {
        val file = file()

        assertTrue(file.startsWith("%PDF-1.3\n"))
        assertTrue(file.endsWith("%%EOF\n"))
    }

    @Test
    fun `the table says where each object is`() {
        val file = file()
        val start = Regex("""startxref\n(\d+)\n""").find(file)!!.groupValues[1].toInt()
        val table = file.substring(start)
        val places = Regex("""(\d{10}) 00000 n \n""").findAll(table).map { it.groupValues[1].toInt() }.toList()

        assertEquals(listOf("xref", "0 9", "0000000000 65535 f "), table.lines().take(3))
        // The catalog, the page list, and a page, its drawing and its picture for each of the two.
        assertEquals(8, places.size)
        places.forEachIndexed { i, place -> assertTrue(file.startsWith("${i + 1} 0 obj\n", place)) }
        assertTrue(table.contains("/Size 9"))
        assertTrue(table.contains("/Root 1 0 R"))
    }

    @Test
    fun `the page list names every page`() {
        val list = file().substringAfter("/Type /Pages").substringBefore("endobj")

        assertTrue(list.contains("/Count 2"))
        assertEquals(2, Regex("""\d+ 0 R""").findAll(list).count())
    }

    @Test
    fun `each page is the size of the paper, with its picture over all of it`() {
        val file = file()

        assertEquals(2, Regex("""/MediaBox \[0 0 595\.40 841\.70]""").findAll(file).count())
        assertEquals(2, Regex("""595\.40 0 0 841\.70 0\.00 0\.00 cm""").findAll(file).count())
    }

    @Test
    fun `the pictures are in the file as they were given`() {
        val file = file()
        val streams =
            Regex("""/Width 2481 /Height 3507 .*?/Filter /DCTDecode /Length (\d+) >>\nstream\n""")
                .findAll(file)
                .map { found ->
                    val from = found.range.last + 1
                    val length = found.groupValues[1].toInt()
                    assertTrue(file.startsWith("\nendstream", from + length))
                    file.substring(from, from + length).toByteArray(Charsets.ISO_8859_1)
                }.toList()

        assertEquals(2, streams.size)
        pictures.zip(streams).forEach { (given, written) -> assertArrayEquals(given, written) }
    }

    @Test
    fun `the drawing's length is right`() {
        val drawing = Regex("""<< /Length (\d+) >>\nstream\n(.*?)\nendstream""", RegexOption.DOT_MATCHES_ALL)

        drawing.findAll(file()).toList().let { found ->
            assertEquals(2, found.size)
            found.forEach { assertEquals(it.groupValues[1].toInt(), it.groupValues[2].length) }
        }
    }

    @Test
    fun `a picture lies where it was put, counted from the bottom, on a sheet with room to cut`() {
        val out = ByteArrayOutputStream()
        val words = PagePicture.exact(PageSize(1, 1)) { intArrayOf(0) }
        val pdf = PicturePdf(out)
        pdf.page(100f, 200f, listOf(PlacedPicture(words, Box(10f, 20f, 50f, 30f))), bleed = 8.5f)
        pdf.finish()
        val file = out.toString(Charsets.ISO_8859_1)

        // 200 high, less 20 above it and its own 30, and 8.5 of the bleed: 158.5 from the bottom of the sheet.
        assertTrue(file.contains("q 50.00 0 0 30.00 18.50 158.50 cm /P0 Do Q"))
        assertTrue(file.contains("/MediaBox [0 0 117.00 217.00] /BleedBox [0 0 117.00 217.00]"))
        assertTrue(file.contains("/TrimBox [8.50 8.50 108.50 208.50]"))
        assertTrue(file.contains("/ColorSpace /DeviceRGB"))
    }

    @Test
    fun `the pictures' colour profile is in the file once, and every picture points to it`() {
        val out = ByteArrayOutputStream()
        val jpeg = jpegWith("ICC_PROFILE\u0000\u0001\u0001colours")
        val pdf = PicturePdf(out)
        val words = PlacedPicture(PagePicture.exact(PageSize(1, 1)) { intArrayOf(0) }, Box(0f, 0f, 9f, 9f))
        repeat(2) { pdf.page(595.4f, 841.7f, listOf(whole(jpeg), words)) }
        pdf.finish()
        val file = out.toString(Charsets.ISO_8859_1)

        val profile = Regex("""3 0 obj\n<< /N 3 /Alternate /DeviceRGB /Length 7 >>\nstream\ncolours\nendstream""")
        assertTrue(profile.containsMatchIn(file))
        assertEquals(4, Regex("""/ColorSpace \[/ICCBased 3 0 R]""").findAll(file).count())
        assertEquals(1, Regex("/Alternate").findAll(file).count())
        assertEquals(2, Regex("""/XObject << /P0 \d+ 0 R /P1 \d+ 0 R >>""").findAll(file).count())
        assertTrue(file.contains("cm /P0 Do Q\nq 9.00"), "the words are drawn after the photos")
    }
}
