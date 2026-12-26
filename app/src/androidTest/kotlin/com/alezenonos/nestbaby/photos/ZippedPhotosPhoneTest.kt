package com.alezenonos.nestbaby.photos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A photo in a saved copy is one the phone can draw, straight from the zip file. */
@RunWith(AndroidJUnit4::class)
class ZippedPhotosPhoneTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val place = File(openCopies(context.cacheDir), "test")

    @Test
    fun aPhotoInACopyIsReadAsAPicture() =
        runBlocking<Unit> {
            val jpeg = ByteArrayOutputStream()
            val bitmap = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.RED)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, jpeg)
            val saved = ByteArrayOutputStream()
            ZipOutputStream(saved).use { zip ->
                zip.putNextEntry(ZipEntry("entries.csv"))
                zip.write("Date".toByteArray())
                zip.setLevel(Deflater.NO_COMPRESSION)
                zip.putNextEntry(ZipEntry("photos/2026-12-06-a.jpg"))
                zip.write(jpeg.toByteArray())
            }
            val copy = ZippedPhotos(place) { saved.toByteArray().inputStream() }
            val file = copy.files().single { it.name == "2026-12-06-a.jpg" }
            val address = copy.ready(file.address)
            for (pictures in listOf(false, true).map { PhonePictures(context.contentResolver, older = it) }) {
                val full = requireNotNull(pictures.read(address)).full
                val drawn = BitmapFactory.decodeByteArray(full, 0, full.size)
                assertEquals(300 to 200, drawn.width to drawn.height)
                assertTrue(Color.red(drawn.getPixel(150, 100)) > 200)
            }
            copy.close()
            assertFalse(place.exists())
        }

    @Test
    fun aFileThatIsNoZipIsAnError() {
        val copy = ZippedPhotos(place) { "not a zip".byteInputStream() }
        assertThrows(IOException::class.java) { runBlocking { copy.files() } }
        copy.close()
    }
}
