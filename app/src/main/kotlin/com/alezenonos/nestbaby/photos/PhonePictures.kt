package com.alezenonos.nestbaby.photos

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.graphics.scale
import androidx.core.net.toUri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Reads pictures through [resolver] and draws them again as JPEG files, the right way up and at the size they
 * were taken, up to [PhotoSize.FULL]'s. Drawing them again is what leaves out the place, the camera and everything
 * else the original file says. [older] uses the decoder Android 8 has, which tests also ask for on newer phones.
 * Addresses of [camera] are photos taken in the app.
 */
class PhonePictures(
    private val resolver: ContentResolver,
    private val worker: CoroutineDispatcher = Dispatchers.IO,
    private val older: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.P,
    private val camera: String? = null,
) : PictureReader {
    override suspend fun read(address: String): Picture? =
        withContext(worker) {
            val small = drawn(address, PhotoSize.SMALL.longSide)?.jpeg(QUALITIES)
            val full = small?.let { largest(address) }
            if (full == null) null else Picture(small, full)
        }

    /** The full copy, or a smaller one on a phone without the memory for a large picture. */
    private fun largest(address: String): ByteArray? =
        try {
            drawn(address, PhotoSize.FULL.longSide)?.jpeg(FULL_QUALITIES)
        } catch (_: OutOfMemoryError) {
            drawn(address, SHORT_OF_MEMORY)?.jpeg(FULL_QUALITIES)
        }

    override suspend fun preview(address: String): ByteArray? =
        withContext(worker) {
            drawn(address, PhotoSize.SMALL.longSide)?.jpeg(QUALITIES)
        }

    override suspend fun drop(address: String) {
        val uri = address.toUri()
        if (camera != null && uri.authority == camera) withContext(worker) { resolver.delete(uri, null, null) }
    }

    private fun drawn(
        address: String,
        longSide: Int,
    ): Bitmap? =
        try {
            val uri = address.toUri()
            if (older || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                olderDecoded(uri, longSide)
            } else {
                decoded(uri, longSide)
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            // The phone let the app read the picture only for a while.
            null
        }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decoded(
        uri: Uri,
        longSide: Int,
    ): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val fit = PictureSize(info.size.width, info.size.height).within(longSide)
            decoder.setTargetSize(fit.width, fit.height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    /** Android 8: the older decoder, which leaves turning the picture the right way up to the app. */
    private fun olderDecoded(
        uri: Uri,
        longSide: Int,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options()
        options.inSampleSize = PictureSize(bounds.outWidth, bounds.outHeight).halvesFor(longSide)
        val upright = resolver.openInputStream(uri)?.use { upright(ExifInterface(it)) } ?: Matrix()
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        return bitmap?.within(longSide)?.drawnWith(upright)
    }

    /** What makes a picture with this [exif] upright: a flip from side to side first, then a turn. */
    private fun upright(exif: ExifInterface) =
        Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }

    private fun Bitmap.drawnWith(change: Matrix): Bitmap = Bitmap.createBitmap(this, 0, 0, width, height, change, true)

    private fun Bitmap.within(longSide: Int): Bitmap {
        val fit = PictureSize(width, height).within(longSide)
        return scale(fit.width, fit.height)
    }

    private companion object {
        val QUALITIES = listOf(85)

        /** High first: these are the copies that are printed. */
        val FULL_QUALITIES = listOf(92, 85, 70, 50)

        /** Sharp on a screen, and a ninth of the memory. */
        const val SHORT_OF_MEMORY = 2000
    }
}
