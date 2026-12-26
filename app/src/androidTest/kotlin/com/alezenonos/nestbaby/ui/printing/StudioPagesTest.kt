package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.printing.BLEED
import com.alezenonos.nestbaby.printing.StudioSize
import com.alezenonos.nestbaby.printing.colourProfile
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

/** Design (2026-12-25-print-studio-design.md): what a studio gets, read back by the phone's own readers. */
@RunWith(AndroidJUnit4::class)
class StudioPagesTest {
    private val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "studio.pdf")
    private val day = LocalDate.of(2026, 12, 14)
    private val beach = Memory("Στην παραλία 🏖️", day, YOU, "Très bien !", id = "beach")
    private val word = Memory("First word", day, "Sam", "Mama", id = "word")

    @After
    fun tidy() {
        file.delete()
    }

    private fun pages(size: StudioSize): PrintedPages {
        val picture = createBitmap(4000, 3000).apply { eraseColor(Color.RED) }
        val red = ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
        val withPhoto = PrintedMemory(beach, listOf(PrintedPhoto(Photo("p", beach.id), PhotoSize.FULL, 4f / 3)))
        val memories = listOf(withPhoto, PrintedMemory(word, emptyList()))
        val paper = PrintPaper(size.width, size.height, size = size.page)
        return PrintedPages(memories, PrintedFor(LocalDate.of(2025, 12, 14), "Alex"), paper) { _, _ -> red }
    }

    @Test
    fun aBookHasRoomToCutAProfileAndSharpWords() =
        runBlocking {
            val told = mutableListOf<Int>()
            file.outputStream().use { pages(StudioSize.SQUARE).write(listOf(0, 1), it, BLEED) { page -> told += page } }
            assertEquals(listOf(0, 1), told)

            val text = file.readText(Charsets.ISO_8859_1)
            assertTrue("it says which colours it means", text.contains("/ICCBased"))
            // 20 cm is 566.9 points, and 3 mm 8.5.
            assertTrue(Regex("""/TrimBox \[8\.\d+ 8\.\d+ 575\.\d+ 575\.\d+]""").containsMatchIn(text))

            val pdf = PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
            pdf.use {
                assertEquals(2, it.pageCount)
                val first = it.look(0)
                assertEquals(584.0, first.width.toDouble(), 1.0)
                val photo = first[first.width / 2, first.height / 3]
                assertTrue("the photo is red", Color.red(photo) > 200 && Color.green(photo) < 60)
                assertEquals("the edge is white", Color.WHITE, first[2, 2])
                assertTrue("words under the photo", first.hasInk(first.height * 2 / 3 until first.height))
                assertTrue("words on their colour", it.look(1).hasInk(first.height / 3 until first.height * 2 / 3))
            }
        }

    @Test
    fun aPhotoLabGetsAPictureOfEachPageAtItsSize() =
        runBlocking {
            val told = mutableListOf<Pair<Int, Int>>()
            val saved = mutableMapOf<Int, ByteArray>()
            val card = pages(StudioSize.CARD)
            card.pictures({ told += it to saved.size }) { number, jpeg -> saved[number] = jpeg }
            assertEquals("told before each page", listOf(0 to 0, 1 to 1), told)

            assertEquals(setOf(0, 1), saved.keys)
            val first = saved.getValue(0)
            assertEquals("300 dots an inch", listOf<Byte>(1, 1, 44, 1, 44), first.slice(13..17))
            assertNotNull("it says which colours it means", colourProfile(first))
            val picture = BitmapFactory.decodeByteArray(first, 0, first.size)
            assertEquals(1181.0, picture.width.toDouble(), 1.0)
            assertEquals(1772.0, picture.height.toDouble(), 1.0)
            assertTrue("words under the photo", picture.hasInk(picture.height * 2 / 3 until picture.height))
        }

    @Test
    fun aPosterFitsInMemoryAndSaysItsDotsAnInch() =
        runBlocking {
            val saved = mutableMapOf<Int, ByteArray>()
            val poster = checkNotNull(StudioSize.other("60", "90"))
            pages(poster).pictures { number, jpeg -> saved[number] = jpeg }

            val first = saved.getValue(0)
            // Within the dots an A3 page has at 300 an inch, 23.6 by 35.4 inches leave 144 or 145.
            assertTrue(first[15].toInt() and 0xFF in 144..145)
            val shape = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(first, 0, first.size, shape)
            assertEquals(2.0 / 3, shape.outWidth.toDouble() / shape.outHeight, 0.001)
        }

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
}
