package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.graphics.createBitmap
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.picture
import com.alezenonos.nestbaby.printing.Box
import com.alezenonos.nestbaby.printing.PagePicture
import com.alezenonos.nestbaby.printing.PageSize
import com.alezenonos.nestbaby.printing.PicturePdf
import com.alezenonos.nestbaby.printing.PlacedPicture
import com.alezenonos.nestbaby.printing.PlannedPage
import com.alezenonos.nestbaby.printing.atDotsPerInch
import com.alezenonos.nestbaby.printing.pageSize
import com.alezenonos.nestbaby.printing.paperOf
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Paper of this [width] and [height] in thousandths of an inch, whose outer [unprintable] the printer cannot reach,
 * drawn at [size].
 */
internal class PrintPaper(
    val width: Int,
    val height: Int,
    val unprintable: Int = 0,
    val size: PageSize = pageSize(width, height),
)

/** The pages of [memories] on one kind of [paper]. [load] gives a copy of a photo as an image file. */
internal class PrintedPages(
    memories: List<PrintedMemory>,
    about: PrintedFor,
    private val paper: PrintPaper,
    private val load: suspend (Photo, PhotoSize) -> ByteArray?,
) {
    private class Page(
        val of: PrintedMemory,
        val drawing: MemoryPages,
        val plan: PlannedPage,
    )

    private val size = paper.size

    /** How many dots a point, 1/72 inch, is. */
    private val point = size.width * PER_INCH / paper.width / POINTS
    private val pages: List<Page>

    init {
        val sheet = Sheet(paperOf(size, paper.unprintable * point * POINTS / PER_INCH), point)
        pages =
            memories.flatMap { printed ->
                val drawing = MemoryPages(printed.memory, printed.photos.map { it.shape }, sheet, about)
                drawing.pages.map { Page(printed, drawing, it) }
            }
    }

    val count get() = pages.size

    /**
     * Writes the pages with these [numbers], counted from 0, to [out] as a PDF file, one at a time, telling [onPage]
     * before each. Each sheet has a [bleed] around it, in thousandths of an inch, for a studio to cut off.
     */
    suspend fun write(
        numbers: List<Int>,
        out: OutputStream,
        bleed: Int = 0,
        onPage: (Int) -> Unit = {},
    ) {
        val pdf = PicturePdf(out)
        val sheet = createBitmap(size.width, size.height)
        try {
            numbers.forEach { number ->
                coroutineContext.ensureActive()
                onPage(number)
                val page = pages[number]
                drawPhotos(page, sheet)
                val whole = Box(0f, 0f, paper.width.points(), paper.height.points())
                val photos = PlacedPicture(PagePicture.photo(sheet.jpeg(), size), whole)
                pdf.page(whole.width, whole.height, listOfNotNull(photos, words(page)), bleed.points())
            }
        } finally {
            sheet.recycle()
        }
        pdf.finish()
    }

    /** Gives [save] each page as a JPEG picture, with its number from 0, telling [onPage] before it is drawn. */
    suspend fun pictures(
        onPage: (Int) -> Unit = {},
        save: suspend (Int, ByteArray) -> Unit,
    ) {
        val sheet = createBitmap(size.width, size.height)
        try {
            pages.forEachIndexed { number, page ->
                coroutineContext.ensureActive()
                onPage(number)
                drawPhotos(page, sheet)
                page.drawing.drawWords(Canvas(sheet), page.plan, alone = false)
                save(number, sheet.jpeg().atDotsPerInch((point * POINTS).roundToInt()))
            }
        } finally {
            sheet.recycle()
        }
    }

    /** The words of [page] as a picture of their own, finer than the photos: small type needs more dots to be sharp. */
    private fun words(page: Page): PlacedPicture? {
        val box = page.drawing.wordsBox(page.plan) ?: return null
        val finer = minOf(FINER, sqrt(MOST_WORDS / (box.width * box.height)))
        val fine = PageSize(ceil(box.width * finer).toInt(), ceil(box.height * finer).toInt())
        val words = createBitmap(fine.width, fine.height)
        try {
            val canvas = Canvas(words)
            canvas.scale(fine.width / box.width, fine.height / box.height)
            canvas.translate(-box.left, -box.top)
            page.drawing.drawWords(canvas, page.plan, alone = true)
            val row = IntArray(fine.width)
            val picture =
                PagePicture.exact(fine) { y -> row.also { words.getPixels(it, 0, fine.width, 0, y, fine.width, 1) } }
            val place = Box(box.left / point, box.top / point, box.width / point, box.height / point)
            return PlacedPicture(picture, place)
        } finally {
            words.recycle()
        }
    }

    private suspend fun drawPhotos(
        page: Page,
        sheet: Bitmap,
    ) {
        val bitmaps = mutableListOf<Bitmap>()
        try {
            // A page that carries on a long note has none.
            page.plan.photos.zip(page.of.photos).forEach { (box, photo) ->
                bitmaps += picture(photo, ceil(maxOf(box.width, box.height)).toInt())
            }
            page.drawing.drawPhotos(Canvas(sheet), page.plan) { bitmaps[it] }
        } finally {
            bitmaps.forEach { it.recycle() }
        }
    }

    /** The parent was told which photos are missing, so another one missing now stops the print. */
    private suspend fun picture(
        printed: PrintedPhoto,
        longSide: Int,
    ): Bitmap =
        load(printed.photo, printed.size)?.picture(longSide)
            ?: throw IOException("A photo is gone")

    private fun Bitmap.jpeg(): ByteArray {
        val out = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        return out.toByteArray()
    }

    private fun Int.points() = this / PER_INCH * POINTS

    private companion object {
        const val PER_INCH = 1000f
        const val POINTS = 72
        const val QUALITY = 92

        /** Words at 600 dots an inch on a page at 300. */
        const val FINER = 2f

        /** The most dots a page's words take, 80 MB of memory: a full page of A4 is then a little less fine. */
        const val MOST_WORDS = 20_000_000f
    }
}
