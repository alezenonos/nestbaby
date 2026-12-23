package com.alezenonos.nestbaby.photos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File

/** Design (2026-12-23-photos-on-memories-design.md): two sizes, drawn afresh without the place it was taken. */
@RunWith(AndroidJUnit4::class)
class PhonePicturesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "picked.jpg")
    private val pictures = PhonePictures(context.contentResolver)

    @After
    fun tidy() {
        file.delete()
    }

    @Test
    fun aPhotoIsMadeSmallerTurnedUprightAndLosesItsPlace() =
        runBlocking<Unit> {
            // 3000 by 1500 as stored, taken with the phone on its side: upright it is 1500 by 3000, red on top.
            val bitmap = Bitmap.createBitmap(3000, 1500, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.BLUE)
            bitmap.setPixels(IntArray(1500 * 1500) { Color.RED }, 0, 1500, 0, 0, 1500, 1500)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            ExifInterface(file).run {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                setLatLong(35.17, 33.36)
                setAttribute(ExifInterface.TAG_MAKE, "Camera maker")
                saveAttributes()
            }
            assertNotNull("the picture starts with a place", ExifInterface(file).latLong)

            val picture = requireNotNull(pictures.read(Uri.fromFile(file).toString()))
            for ((bytes, width, height) in listOf(
                Triple(picture.full, 1024, 2048),
                Triple(picture.small, 480, 960),
            )) {
                val drawn = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                assertEquals(listOf(width, height), listOf(drawn.width, drawn.height))
                assertTrue("red on top", Color.red(drawn.getPixel(width / 2, height / 8)) > 200)
                assertTrue("blue below", Color.blue(drawn.getPixel(width / 2, height * 7 / 8)) > 200)
                val kept = ExifInterface(ByteArrayInputStream(bytes))
                assertNull(kept.latLong)
                assertNull(kept.getAttribute(ExifInterface.TAG_MAKE))
                assertTrue("under the store's 3 MB", bytes.size < 3_000_000)
            }
        }

    @Test
    fun whatIsNotAPictureIsNotRead() =
        runBlocking<Unit> {
            file.writeText("not a picture")
            assertNull(pictures.read(Uri.fromFile(file).toString()))
            assertNull(pictures.preview(Uri.fromFile(File(context.cacheDir, "missing.jpg")).toString()))
        }

    @Test
    fun theKeysOpenAgainFromThePhonesKeyStorageAndADamagedCopyDoesNot() {
        val sealed = KeystoreSafe().seal("the family's keys".toByteArray())
        assertTrue("not readable as it lies", !String(sealed).contains("family"))
        assertArrayEquals("the family's keys".toByteArray(), KeystoreSafe().open(sealed))
        sealed[sealed.lastIndex] = (sealed.last() + 1).toByte()
        assertNull(KeystoreSafe().open(sealed))
        assertNull(KeystoreSafe().open(ByteArray(3)))
    }
}
