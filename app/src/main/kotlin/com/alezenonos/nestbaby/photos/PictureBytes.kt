package com.alezenonos.nestbaby.photos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

/** The size of the picture in this file; null when it holds none. */
fun ByteArray.pictureSize(): PictureSize? {
    val about = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(this, 0, size, about)
    return if (about.outWidth > 0 && about.outHeight > 0) PictureSize(about.outWidth, about.outHeight) else null
}

/**
 * The picture in this file, read no larger than it takes to have [longSide] on its longer side, for a full photo
 * takes 50 MB of memory or more; null when it holds none.
 */
fun ByteArray.picture(longSide: Int): Bitmap? {
    val whole = pictureSize() ?: return null
    val options = BitmapFactory.Options().apply { inSampleSize = whole.halvesFor(longSide) }
    return BitmapFactory.decodeByteArray(this, 0, size, options)
}

/** Under the store's 10 MB, with room for what encrypting adds. */
private const val LARGEST_FILE = 10_000_000

/** This as a file the store takes: at the next of [qualities] if a very detailed picture is too large. */
internal fun Bitmap.jpeg(qualities: List<Int>): ByteArray {
    val files =
        qualities.asSequence().map { quality ->
            ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
        }
    return files.firstOrNull { it.size <= LARGEST_FILE } ?: files.last()
}
