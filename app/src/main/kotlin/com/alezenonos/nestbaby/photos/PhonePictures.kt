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
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Reads pictures through [resolver] and draws them again as JPEG files, the right way up. Drawing them
 * again is what leaves out the place, the camera and everything else the original file says. [older] uses the
 * decoder Android 8 has, which tests also ask for on newer phones. Addresses of [camera] are photos taken in the app.
 */
class PhonePictures(
    private val resolver: ContentResolver,
    private val worker: CoroutineDispatcher = Dispatchers.IO,
    private val older: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.P,
    private val camera: String? = null,
) : PictureReader {
    override suspend fun read(address: String): Picture? =
        withContext(worker) {
            drawn(address, PhotoSize.FULL)?.let { Picture(small = file(it.within(PhotoSize.SMALL)), full = file(it)) }
        }

    override suspend fun preview(address: String): ByteArray? =
        withContext(worker) {
            drawn(address, PhotoSize.SMALL)?.let(::file)
        }

    override suspend fun drop(address: String) {
        val uri = address.toUri()
        if (camera != null && uri.authority == camera) withContext(worker) { resolver.delete(uri, null, null) }
    }

    private fun drawn(
        address: String,
        size: PhotoSize,
    ): Bitmap? =
        try {
            val uri = address.toUri()
            if (older || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                olderDecoded(uri, size)
            } else {
                decoded(uri, size)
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
        size: PhotoSize,
    ): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val fit = PictureSize(info.size.width, info.size.height).within(size.longSide)
            decoder.setTargetSize(fit.width, fit.height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    /** Android 8: the older decoder, which leaves turning the picture the right way up to the app. */
    private fun olderDecoded(
        uri: Uri,
        size: PhotoSize,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply { inSampleSize = 1 }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / (options.inSampleSize * 2) >= size.longSide) options.inSampleSize *= 2
        val upright = resolver.openInputStream(uri)?.use { upright(ExifInterface(it)) } ?: Matrix()
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        return bitmap?.within(size)?.drawnWith(upright)
    }

    /** What makes a picture with this [exif] upright: a flip from side to side first, then a turn. */
    private fun upright(exif: ExifInterface) =
        Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }

    private fun Bitmap.drawnWith(change: Matrix): Bitmap = Bitmap.createBitmap(this, 0, 0, width, height, change, true)

    private fun Bitmap.within(size: PhotoSize): Bitmap {
        val fit = PictureSize(width, height).within(size.longSide)
        return scale(fit.width, fit.height)
    }

    /** [bitmap] as a file the store takes: at lower quality if a very detailed picture would be too large. */
    private fun file(bitmap: Bitmap): ByteArray =
        QUALITIES
            .asSequence()
            .map { quality ->
                val bytes = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bytes)
                bytes.toByteArray()
            }.let { files -> files.firstOrNull { it.size <= LARGEST_FILE } ?: files.last() }

    private companion object {
        val QUALITIES = listOf(85, 70, 50)

        /** Under the store's 3 MB, with room for what encrypting adds. */
        const val LARGEST_FILE = 3_000_000
    }
}
