package com.alezenonos.nestbaby.printing

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream

/** The file against the PDF format (ISO 32000-1, sections 7.5 and 8.9). */
class PicturePdfTest {
    private val pictures = listOf(byteArrayOf(-1, -40, 1, 2, 3), byteArrayOf(-1, -40, 9))

    private fun file(): String {
        val out = ByteArrayOutputStream()
        val pdf = PicturePdf(out)
        pictures.forEach { pdf.page(595.4f, 841.7f, PagePicture(it, PageSize(2481, 3507))) }
        pdf.finish()
        // Every byte as one character, so places in the text are places in the file.
        return out.toString(Charsets.ISO_8859_1)
    }

    @Test
    fun `it begins and ends as a PDF file`() {
        val file = file()

        assertTrue(file.startsWith("%PDF-1.4\n"))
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
        assertEquals(2, Regex("""595\.40 0 0 841\.70 0 0 cm""").findAll(file).count())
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
}
