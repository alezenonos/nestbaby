package com.alezenonos.nestbaby.photos

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.OutputStream

/** Design (2026-12-26-nappy-photos-design.md): a photo taken for the app leaves no file behind, a picked one stays. */
@RunWith(AndroidJUnit4::class)
class CameraPhotosTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val camera = CameraPhotos(context)
    private val pictures = PhonePictures(context.contentResolver, camera = camera.authority)
    private val picked = File(context.cacheDir, "picked.jpg")

    @After
    fun tidy() {
        camera.clear()
        picked.delete()
    }

    private fun OutputStream.picture() {
        val bitmap = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }
        use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    @Test
    fun aPhotoTakenForTheAppCanBeReadAndIsThenDeleted() =
        runBlocking<Unit> {
            val address = camera.newAddress()
            requireNotNull(context.contentResolver.openOutputStream(address)).picture()
            val folder = File(context.cacheDir, "camera")
            assertEquals(1, folder.list()?.size)
            assertNotNull(pictures.read(address.toString()))
            pictures.drop(address.toString())
            assertEquals(0, folder.list()?.size)
        }

    @Test
    fun aPhotoPickedFromThePhoneStaysWhereItIs() =
        runBlocking<Unit> {
            picked.outputStream().picture()
            pictures.drop(Uri.fromFile(picked).toString())
            assertTrue(picked.exists())
        }

    @Test
    fun theAppAsksForNoCameraPermission() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse(info.requestedPermissions.orEmpty().contains("android.permission.CAMERA"))
    }
}
