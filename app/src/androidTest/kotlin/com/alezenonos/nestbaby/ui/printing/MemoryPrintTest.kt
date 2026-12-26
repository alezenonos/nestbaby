package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAnswers
import android.print.PrintAttributes
import android.print.PrintAttributes.MediaSize
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

/** Design (2026-12-25-print-memories-design.md): what goes to the printer is a PDF that the phone itself can read. */
@RunWith(AndroidJUnit4::class)
class MemoryPrintTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = File(instrumentation.targetContext.cacheDir, "printed.pdf")
    private val day = LocalDate.of(2026, 12, 14)
    private val beach = Memory("Στην παραλία 🏖️", day, YOU, "Très bien !", id = "beach")
    private val long = Memory("A long night", day, "Sam", "She woke and ate.\n".repeat(60), id = "long")
    private val photo = Photo("p", beach.id)
    private val red = jpeg()
    private val answers = PrintAnswers()

    @After
    fun tidy() {
        file.delete()
    }

    private fun jpeg(): ByteArray {
        val picture = createBitmap(1200, 900).apply { eraseColor(Color.RED) }
        return ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray()
    }

    private fun adapter(load: suspend (Photo, PhotoSize) -> ByteArray? = { _, _ -> red }): MemoryPrintAdapter {
        val withPhoto = PrintedMemory(beach, listOf(PrintedPhoto(photo, PhotoSize.FULL, 4f / 3)))
        val memories = listOf(withPhoto, PrintedMemory(long, emptyList()))
        val layout = memoryLayout(PrintedFor(LocalDate.of(2025, 12, 14), "Alex"))
        return MemoryPrintAdapter(memories, layout, "memories.pdf", load)
    }

    private fun MemoryPrintAdapter.layOut(size: MediaSize): String? {
        val paper = PrintAttributes.Builder().setMediaSize(size).build()
        instrumentation.runOnMainSync { onLayout(null, paper, CancellationSignal(), answers.layout, null) }
        return answers.next()
    }

    private fun MemoryPrintAdapter.write(
        pages: PageRange,
        signal: CancellationSignal = CancellationSignal(),
    ): String? {
        val to = ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode("rwt"))
        instrumentation.runOnMainSync { onWrite(arrayOf(pages), to, signal, answers.write) }
        return answers.next()
    }

    private fun <T> read(look: (PdfRenderer) -> T): T =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { PdfRenderer(it).use(look) }

    /** A page as this phone's own reader shows it, a point to a dot. */
    private fun PdfRenderer.look(page: Int): Bitmap =
        openPage(page).use {
            createBitmap(it.width, it.height).also { bitmap ->
                bitmap.eraseColor(Color.WHITE)
                it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            }
        }

    private fun Bitmap.hasInk(rows: IntRange): Boolean {
        val dark = { x: Int, y: Int -> Color.luminance(this[x, y]) < 0.5f }
        return rows.any { y -> (0 until width).any { x -> dark(x, y) } }
    }

    @Test
    fun aMemoryPrintsItsPhotoAndWordsAndALongNoteCarriesOn() {
        val adapter = adapter()
        assertEquals("laid out 4 pages, changed true", adapter.layOut(MediaSize.ISO_A4))
        assertEquals("wrote ${listOf(PageRange.ALL_PAGES)}", adapter.write(PageRange.ALL_PAGES))

        read { pdf ->
            assertEquals(4, pdf.pageCount)
            val first = pdf.look(0)
            assertEquals(595.0, first.width.toDouble(), 1.0)
            assertEquals(842.0, first.height.toDouble(), 1.0)
            val photo = first[first.width / 2, first.height / 3]
            assertTrue("the photo is red", Color.red(photo) > 200 && Color.green(photo) < 60)
            assertEquals("the edge stays white", Color.WHITE, first[5, 5])
            assertTrue("words under the photo", first.hasInk(first.height * 2 / 3 until first.height))
            assertTrue("the note's last page has words", pdf.look(3).hasInk(0 until 842))
        }
    }

    @Test
    fun onlyTheAskedPagesAreWrittenOnTheChosenPaper() {
        val adapter = adapter()
        adapter.layOut(MediaSize.ISO_A4)
        assertTrue(adapter.layOut(MediaSize.NA_INDEX_4X6).orEmpty().endsWith("changed true"))
        assertTrue(adapter.layOut(MediaSize.NA_INDEX_4X6).orEmpty().endsWith("changed false"))
        assertEquals("wrote ${listOf(PageRange(0, 0))}", adapter.write(PageRange(0, 0)))

        read { pdf ->
            assertEquals(1, pdf.pageCount)
            assertEquals(288.0, pdf.look(0).width.toDouble(), 1.0)
        }
    }

    @Test
    fun aPhotoThatGoesMissingWhilePrintingStopsThePrint() {
        val adapter = adapter { _, _ -> null }
        adapter.layOut(MediaSize.ISO_A4)

        assertEquals("failed", adapter.write(PageRange.ALL_PAGES))
    }

    @Test
    fun aPhoneShortOfMemorySaysSoAndGoesOn() {
        val adapter = adapter { _, _ -> throw OutOfMemoryError() }
        adapter.layOut(MediaSize.ISO_A4)

        assertEquals("failed", adapter.write(PageRange.ALL_PAGES))
    }

    @Test
    fun aCancelledWriteIsAnsweredOnce() {
        val adapter = adapter()
        adapter.layOut(MediaSize.ISO_A4)

        assertEquals("cancelled", adapter.write(PageRange.ALL_PAGES, CancellationSignal().apply { cancel() }))
        assertNull(answers.next(seconds = 2))
    }

    @Test
    fun photosThatCannotBeHadAreCounted() =
        runBlocking {
            val photos = listOf(photo, Photo("gone", beach.id), Photo("broken", beach.id))
            val ready =
                readyToPrint(listOf(beach, long), { if (it == beach) photos else emptyList() }) { asked, size ->
                    when {
                        asked.id == "broken" -> byteArrayOf(1, 2, 3)
                        // Only its small copy is here.
                        asked.id == "p" && size == PhotoSize.SMALL -> red
                        else -> null
                    }
                }

            assertEquals(2, ready.without)
            assertEquals(listOf(1, 0), ready.memories.map { it.photos.size })
            val (printed) = ready.memories.first().photos
            assertEquals(4f / 3, printed.shape, 0.001f)
            assertEquals(PhotoSize.SMALL, printed.size)
        }
}
