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
    private val onAndroid8 = PhonePictures(context.contentResolver, older = true)

    @After
    fun tidy() {
        file.delete()
    }

    @Test
    fun aPhotoKeepsItsSizeIsTurnedUprightAndLosesItsPlace() =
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

            val read = listOf(pictures, onAndroid8).map { requireNotNull(it.read(Uri.fromFile(file).toString())) }
            for ((bytes, width, height) in read.flatMap {
                listOf(Triple(it.full, 1500, 3000), Triple(it.small, 480, 960))
            }) {
                val drawn = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                assertEquals(listOf(width, height), listOf(drawn.width, drawn.height))
                assertTrue("red on top", Color.red(drawn.getPixel(width / 2, height / 8)) > 200)
                assertTrue("blue below", Color.blue(drawn.getPixel(width / 2, height * 7 / 8)) > 200)
                val kept = ExifInterface(ByteArrayInputStream(bytes))
                assertNull(kept.latLong)
                assertNull(kept.getAttribute(ExifInterface.TAG_MAKE))
                assertTrue("under the store's 10 MB", bytes.size < 10_000_000)
            }
        }

    @Test
    fun aPhotoLargerThanPhonesUsuallyTakeIsMadeSmaller() =
        runBlocking<Unit> {
            val bitmap = Bitmap.createBitmap(8000, 1000, Bitmap.Config.ARGB_8888)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            for (reader in listOf(pictures, onAndroid8)) {
                val picture = requireNotNull(reader.read(Uri.fromFile(file).toString()))
                assertEquals(PictureSize(6000, 750), picture.full.pictureSize())
                assertEquals(PictureSize(960, 120), picture.small.pictureSize())
                // Read by halves, to at least the size asked for.
                val shown = requireNotNull(picture.full.picture(2000))
                assertEquals(3000 to 375, shown.width to shown.height)
            }
        }

    @Test
    fun aMirroredPhotoIsDrawnTheWayTheGalleryShowsIt() =
        runBlocking<Unit> {
            // Stored red on the left and blue on the right. By the EXIF standard, a flip from side to side puts
            // red on the right; "transpose" swaps rows and columns, which puts red on top.
            val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.BLUE)
            bitmap.setPixels(IntArray(200 * 400) { Color.RED }, 0, 200, 0, 0, 200, 400)
            val red =
                mapOf(
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL to (350 to 200),
                    ExifInterface.ORIENTATION_FLIP_VERTICAL to (50 to 200),
                    ExifInterface.ORIENTATION_TRANSPOSE to (200 to 50),
                    ExifInterface.ORIENTATION_TRANSVERSE to (200 to 350),
                )
            for ((orientation, place) in red) {
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                ExifInterface(file).run {
                    setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                    saveAttributes()
                }
                for ((name, reader) in mapOf("this phone" to pictures, "Android 8" to onAndroid8)) {
                    val bytes = requireNotNull(reader.read(Uri.fromFile(file).toString())).full
                    val drawn = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    val (x, y) = place
                    assertTrue("red with $orientation on $name", Color.red(drawn.getPixel(x, y)) > 200)
                    assertTrue("blue across", Color.blue(drawn.getPixel(399 - x, 399 - y)) > 200)
                }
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
