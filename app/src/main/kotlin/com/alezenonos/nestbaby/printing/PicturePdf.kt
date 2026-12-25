package com.alezenonos.nestbaby.printing

import java.io.OutputStream
import java.util.Locale

/** A page drawn as a picture: a [jpeg] file in colour, of this [size]. */
class PagePicture(
    val jpeg: ByteArray,
    val size: PageSize,
)

/**
 * Writes a PDF file to [out] whose every page is one picture. Each goes straight out, so a long file needs no more
 * memory than its largest page: Android's own PDF class keeps every page's photos until the last one is done.
 */
class PicturePdf(
    private val out: OutputStream,
) {
    private var written = 0

    /** Where each object begins, by its number less one. */
    private val places = sortedMapOf<Int, Int>()
    private val pages = mutableListOf<Int>()

    init {
        // The second line is bytes that are not text, so nothing treats the file as text.
        write("%PDF-1.4\n%".toByteArray() + BINARY + '\n'.code.toByte())
    }

    /** Adds a page of this [width] and [height], in points (1/72 inch), with [picture] over all of it. */
    fun page(
        width: Float,
        height: Float,
        picture: PagePicture,
    ) {
        val page = FIRST_PAGE + pages.size * PER_PAGE
        val (across, down) = points(width) to points(height)
        val drawing = "q $across 0 0 $down 0 0 cm /P Do Q"
        pages += page
        obj(page) {
            write(
                "<< /Type /Page /Parent $PAGES 0 R /MediaBox [0 0 $across $down] /Contents ${page + 1} 0 R " +
                    "/Resources << /XObject << /P ${page + 2} 0 R >> >> >>",
            )
        }
        obj(page + 1) { stream("<< /Length ${drawing.length} >>", drawing.toByteArray()) }
        obj(page + 2) {
            val shape = "/Width ${picture.size.width} /Height ${picture.size.height}"
            stream(
                "<< /Type /XObject /Subtype /Image $shape /ColorSpace /DeviceRGB /BitsPerComponent 8 " +
                    "/Filter /DCTDecode /Length ${picture.jpeg.size} >>",
                picture.jpeg,
            )
        }
    }

    /** Ends the file. */
    fun finish() {
        obj(PAGES) {
            val kids = pages.joinToString(" ") { "$it 0 R" }
            write("<< /Type /Pages /Count ${pages.size} /Kids [$kids] >>")
        }
        obj(CATALOG) { write("<< /Type /Catalog /Pages $PAGES 0 R >>") }
        val table = written
        write("xref\n0 ${places.size + 1}\n")
        write("0000000000 65535 f \n")
        places.values.forEach { write(String.format(Locale.ROOT, "%010d 00000 n \n", it)) }
        write("trailer\n<< /Size ${places.size + 1} /Root $CATALOG 0 R >>\n")
        write("startxref\n$table\n")
        write("%%EOF\n")
        out.flush()
    }

    private fun obj(
        number: Int,
        content: () -> Unit,
    ) {
        places[number] = written
        write("$number 0 obj\n")
        content()
        write("\nendobj\n")
    }

    private fun stream(
        about: String,
        bytes: ByteArray,
    ) {
        write("$about\nstream\n")
        write(bytes)
        write("\nendstream")
    }

    private fun write(text: String) = write(text.toByteArray())

    private fun write(bytes: ByteArray) {
        out.write(bytes)
        written += bytes.size
    }

    private fun points(size: Float) = String.format(Locale.ROOT, "%.2f", size)

    private companion object {
        const val CATALOG = 1
        const val PAGES = 2
        const val FIRST_PAGE = 3

        /** A page, its drawing and its picture. */
        const val PER_PAGE = 3
        val BINARY = byteArrayOf(-30, -29, -49, -45)
    }
}
