package com.alezenonos.nestbaby.printing

import java.io.OutputStream
import java.util.Locale

/** A [picture] over this [box] of a page, in points (1/72 inch) from the page's top left corner. */
class PlacedPicture(
    val picture: PagePicture,
    val box: Box,
)

/**
 * Writes a PDF file to [out] whose pages are pictures. Each goes straight out, so a long file needs no more
 * memory than its largest page: Android's own PDF class keeps every page's photos until the last one is done.
 */
class PicturePdf(
    private val out: OutputStream,
) {
    private var written = 0L

    /** Where each object begins, by its number. */
    private val places = sortedMapOf<Int, Long>()
    private val pages = mutableListOf<Int>()
    private var last = PAGES

    /** The colours of the file's pictures: the number of the first profile a picture brought. */
    private var profile: Int? = null

    init {
        // The second line is bytes that are not text, so nothing treats the file as text.
        write("%PDF-1.3\n%".toByteArray() + BINARY + '\n'.code.toByte())
    }

    /**
     * Adds a page of this [width] and [height], in points, with [pictures] on it, the later ones over the earlier.
     * With a [bleed] the sheet is that much larger on every side, and says where the studio cuts it.
     */
    fun page(
        width: Float,
        height: Float,
        pictures: List<PlacedPicture>,
        bleed: Float = 0f,
    ) {
        val colours = colours(pictures)
        val images = pictures.map { image(it.picture, colours) }
        val drawing =
            pictures.indices.joinToString("\n") { i ->
                val box = pictures[i].box
                // A PDF counts from the bottom of the page.
                val (left, bottom) = points(bleed + box.left) to points(bleed + height - box.bottom)
                "q ${points(box.width)} 0 0 ${points(box.height)} $left $bottom cm /P$i Do Q"
            }
        val contents = obj { stream("<< /Length ${drawing.length} >>", drawing.toByteArray()) }
        val sheet = "[0 0 ${points(width + 2 * bleed)} ${points(height + 2 * bleed)}]"
        val cut = "[${points(bleed)} ${points(bleed)} ${points(bleed + width)} ${points(bleed + height)}]"
        val boxes = if (bleed > 0) "/MediaBox $sheet /BleedBox $sheet /TrimBox $cut" else "/MediaBox $sheet"
        val names = images.withIndex().joinToString(" ") { (i, image) -> "/P$i $image 0 R" }
        pages +=
            obj {
                write(
                    "<< /Type /Page /Parent $PAGES 0 R $boxes /Contents $contents 0 R " +
                        "/Resources << /XObject << $names >> >> >>",
                )
            }
    }

    private fun colours(pictures: List<PlacedPicture>): String {
        val number =
            profile ?: pictures.firstNotNullOfOrNull { it.picture.profile }?.let { bytes ->
                obj { stream("<< /N 3 /Alternate /DeviceRGB /Length ${bytes.size} >>", bytes) }
            }
        profile = number
        return if (number == null) "/DeviceRGB" else "[/ICCBased $number 0 R]"
    }

    private fun image(
        picture: PagePicture,
        colours: String,
    ): Int =
        obj {
            val shape = "/Width ${picture.size.width} /Height ${picture.size.height}"
            stream(
                "<< /Type /XObject /Subtype /Image $shape /ColorSpace $colours /BitsPerComponent 8 " +
                    "/Filter ${picture.filter} /Length ${picture.bytes.size} >>",
                picture.bytes,
            )
        }

    /** Ends the file. */
    fun finish() {
        val kids = pages.joinToString(" ") { "$it 0 R" }
        obj(PAGES) { write("<< /Type /Pages /Count ${pages.size} /Kids [$kids] >>") }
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

    /** Writes an object, and gives its number. */
    private fun obj(
        number: Int = ++last,
        content: () -> Unit,
    ): Int {
        places[number] = written
        write("$number 0 obj\n")
        content()
        write("\nendobj\n")
        return number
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
        val BINARY = byteArrayOf(-30, -29, -49, -45)
    }
}
