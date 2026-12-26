package com.alezenonos.nestbaby.ui.printing

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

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

/** Hands the pages that [layout] makes of [memories] to the phone, for whichever paper is picked there. */
internal class MemoryPrintAdapter(
    private val memories: List<PrintedMemory>,
    private val layout: PageLayout,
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
                PrintedPages(memories, layout, PrintPaper(media.widthMils, media.heightMils, edge), load)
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
