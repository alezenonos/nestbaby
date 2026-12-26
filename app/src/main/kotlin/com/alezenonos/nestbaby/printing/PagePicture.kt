package com.alezenonos.nestbaby.printing

import java.io.ByteArrayOutputStream
import java.util.zip.DeflaterOutputStream

/**
 * A picture for a PDF page: [bytes] as the PDF's own [filter] unpacks them, in colour, of this [size], with the
 * [profile] that says exactly which colours it means, if it brought one.
 */
class PagePicture private constructor(
    val bytes: ByteArray,
    val size: PageSize,
    internal val filter: String,
    internal val profile: ByteArray? = null,
) {
    companion object {
        /** A [jpeg] file, as it is. */
        fun photo(
            jpeg: ByteArray,
            size: PageSize,
        ) = PagePicture(jpeg, size, "/DCTDecode", colourProfile(jpeg))

        /** Exactly the dots that [row] gives, as Android's colour numbers: for words, which a JPEG blurs. */
        fun exact(
            size: PageSize,
            row: (Int) -> IntArray,
        ): PagePicture {
            val packed = ByteArrayOutputStream()
            DeflaterOutputStream(packed).use { out ->
                val line = ByteArray(size.width * COLOURS)
                repeat(size.height) { y ->
                    row(y).forEachIndexed { x, colour ->
                        line[x * COLOURS] = (colour shr RED).toByte()
                        line[x * COLOURS + 1] = (colour shr GREEN).toByte()
                        line[x * COLOURS + 2] = colour.toByte()
                    }
                    out.write(line)
                }
            }
            return PagePicture(packed.toByteArray(), size, "/FlateDecode")
        }

        private const val COLOURS = 3
        private const val RED = 16
        private const val GREEN = 8
    }
}

private const val MARKER = 0xFF
private const val START_OF_PICTURE = 0xDA
private const val PROFILE_PART = 0xE2
private const val PROFILE_NAME = "ICC_PROFILE\u0000"

/** After the name come the part's number and how many there are, a byte each. */
private const val PROFILE_HEAD = PROFILE_NAME.length + 2

/**
 * The description of the colours that a JPEG file carries (an ICC profile), which tells a print studio exactly which
 * red is meant; null when it has none.
 */
fun colourProfile(jpeg: ByteArray): ByteArray? {
    val profile = ByteArrayOutputStream()
    var at = 2
    while (at + SEGMENT_HEAD <= jpeg.size && jpeg.byte(at) == MARKER && jpeg.byte(at + 1) != START_OF_PICTURE) {
        val length = jpeg.byte(at + 2) * BYTE + jpeg.byte(at + 3)
        val from = at + SEGMENT_HEAD
        val end = minOf(at + 2 + length, jpeg.size)
        val part = jpeg.byte(at + 1) == PROFILE_PART && end - from > PROFILE_HEAD
        if (part && String(jpeg, from, PROFILE_NAME.length, Charsets.ISO_8859_1) == PROFILE_NAME) {
            profile.write(jpeg, from + PROFILE_HEAD, end - from - PROFILE_HEAD)
        }
        at += 2 + length
    }
    return profile.toByteArray().takeIf { it.isNotEmpty() }
}

/** This JPEG file, saying that it has so many [dots] an inch, so that it opens at its size on paper. */
fun ByteArray.atDotsPerInch(dots: Int): ByteArray {
    val named = size > DENSITY + 4 && String(this, NAME, "JFIF".length, Charsets.ISO_8859_1) == "JFIF"
    if (!named) return this
    val told = byteArrayOf(PER_INCH, (dots / BYTE).toByte(), dots.toByte(), (dots / BYTE).toByte(), dots.toByte())
    return copyOf().also { told.copyInto(it, DENSITY) }
}

private fun ByteArray.byte(at: Int) = this[at].toInt() and MARKER

private const val BYTE = 256
private const val SEGMENT_HEAD = 4

// Places in a JPEG file that begins as most do, with a JFIF segment.
private const val NAME = 6
private const val DENSITY = 13
private const val PER_INCH: Byte = 1
