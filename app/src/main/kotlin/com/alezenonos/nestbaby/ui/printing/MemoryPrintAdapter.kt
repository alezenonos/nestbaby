package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import androidx.core.graphics.createBitmap
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.picture
import com.alezenonos.nestbaby.printing.PagePicture
import com.alezenonos.nestbaby.printing.PicturePdf
import com.alezenonos.nestbaby.printing.PlannedPage
import com.alezenonos.nestbaby.printing.pageSize
import com.alezenonos.nestbaby.printing.paperOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil

/** A photo that prints from its copy of this [size], and its [shape]: its width over its height. */
internal class PrintedPhoto(
    val photo: Photo,
    val size: PhotoSize,
    val shape: Float,
)

/** A memory to print, with those of its photos that can be had. */
internal class PrintedMemory(
    val memory: Memory,
    val photos: List<PrintedPhoto>,
)

/**
 * The pages of [memories] on one kind of paper, of this [width] and [height] in thousandths of an inch, whose outer
 * [unprintable] the printer cannot reach. [load] gives a copy of a photo as an image file.
 */
internal class PrintedPages(
    memories: List<PrintedMemory>,
    about: PrintedFor,
    private val width: Int,
    private val height: Int,
    unprintable: Int,
    private val load: suspend (Photo, PhotoSize) -> ByteArray?,
) {
    private class Page(
        val of: PrintedMemory,
        val drawing: MemoryPages,
        val plan: PlannedPage,
    )

    private val size = pageSize(width, height)
    private val pages: List<Page>

    init {
        val dots = size.width.toFloat() / width
        val sheet = Sheet(paperOf(size, unprintable * dots), point = dots * PER_INCH / POINTS)
        pages =
            memories.flatMap { printed ->
                val drawing = MemoryPages(printed.memory, printed.photos.map { it.shape }, sheet, about)
                drawing.pages.map { Page(printed, drawing, it) }
            }
    }

    val count get() = pages.size

    /** Writes the pages with these [numbers], counted from 0, to [out] as a PDF file, one at a time. */
    suspend fun write(
        numbers: List<Int>,
        out: OutputStream,
    ) {
        val pdf = PicturePdf(out)
        val sheet = createBitmap(size.width, size.height)
        try {
            numbers.forEach { number ->
                coroutineContext.ensureActive()
                draw(pages[number], sheet)
                val jpeg = ByteArrayOutputStream()
                sheet.compress(Bitmap.CompressFormat.JPEG, QUALITY, jpeg)
                val (across, down) = width / PER_INCH * POINTS to height / PER_INCH * POINTS
                pdf.page(across, down, PagePicture(jpeg.toByteArray(), size))
            }
        } finally {
            sheet.recycle()
        }
        pdf.finish()
    }

    private suspend fun draw(
        page: Page,
        sheet: Bitmap,
    ) {
        val bitmaps = mutableListOf<Bitmap>()
        try {
            // A page that carries on a long note has none.
            page.plan.photos.zip(page.of.photos).forEach { (box, photo) ->
                bitmaps += picture(photo, ceil(maxOf(box.width, box.height)).toInt())
            }
            page.drawing.draw(Canvas(sheet), page.plan) { bitmaps[it] }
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

    private companion object {
        const val PER_INCH = 1000f
        const val POINTS = 72
        const val QUALITY = 92
    }
}

/** Hands the pages of [memories] to the phone's print screen, on whichever paper the parent picks there. */
internal class MemoryPrintAdapter(
    private val memories: List<PrintedMemory>,
    private val about: PrintedFor,
    private val fileName: String,
    private val load: suspend (Photo, PhotoSize) -> ByteArray?,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) : PrintDocumentAdapter() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var pages: PrintedPages? = null
    private var laidOutFor: List<Int>? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) = work(cancellationSignal, callback::onLayoutCancelled, { callback.onLayoutFailed(it) }) {
        val media = newAttributes.mediaSize ?: PrintAttributes.MediaSize.ISO_A4
        val edge = newAttributes.minMargins?.run { maxOf(maxOf(leftMils, rightMils), maxOf(topMils, bottomMils)) } ?: 0
        val paper = listOf(media.widthMils, media.heightMils, edge)
        val changed = paper != laidOutFor
        val laidOut =
            pages?.takeUnless { changed } ?: withContext(worker) {
                PrintedPages(memories, about, media.widthMils, media.heightMils, edge, load)
            }
        pages = laidOut
        laidOutFor = paper
        val info =
            PrintDocumentInfo
                .Builder(fileName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(laidOut.count)
                .build()
        callback.onLayoutFinished(info, changed)
    }

    override fun onWrite(
        ranges: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) = work(cancellationSignal, callback::onWriteCancelled, { callback.onWriteFailed(it) }) {
        val laidOut = pages ?: throw IOException("Nothing is laid out")
        val numbers = (0 until laidOut.count).filter { page -> ranges.any { page in it.start..it.end } }
        withContext(worker) {
            ParcelFileDescriptor.AutoCloseOutputStream(destination).buffered().use { laidOut.write(numbers, it) }
        }
        callback.onWriteFinished(ranges)
    }

    override fun onFinish() = scope.cancel()

    /** Runs [task] off the caller's back, answering in every case, as the print screen waits for an answer. */
    private fun work(
        signal: CancellationSignal?,
        onCancelled: () -> Unit,
        onFailed: (String?) -> Unit,
        task: suspend () -> Unit,
    ) {
        // Starts at once, so that a cancel that comes early is answered too.
        val job =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    task()
                } catch (e: CancellationException) {
                    onCancelled()
                    throw e
                } catch (_: IOException) {
                    onFailed(FAILED)
                } catch (_: OutOfMemoryError) {
                    // A page and its photos are large; the rest of the app goes on.
                    onFailed(FAILED)
                }
            }
        signal?.setOnCancelListener { job.cancel() }
    }

    private companion object {
        const val FAILED = "The pages could not be made. Try again."
    }
}
