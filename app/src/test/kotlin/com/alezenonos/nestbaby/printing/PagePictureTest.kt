package com.alezenonos.nestbaby.printing

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import java.util.zip.InflaterInputStream

/** A JPEG file's first bytes with a colour segment (APP2) for each of [parts], then the start of its picture. */
internal fun jpegWith(vararg parts: String): ByteArray {
    val name = "JFIF\u0000".toByteArray()
    val head = byteArrayOf(-1, -40, -1, -32, 0, 16) + name + byteArrayOf(1, 1, 0, 0, 1, 0, 1, 0, 0)
    val colours =
        parts.map { part ->
            val bytes = part.toByteArray(Charsets.ISO_8859_1)
            val length = bytes.size + 2
            byteArrayOf(-1, -30, (length / 256).toByte(), length.toByte()) + bytes
        }
    return colours.fold(head, ByteArray::plus) + byteArrayOf(-1, -38, 0, 2, 5, 5)
}

/** The JPEG format (ITU T.81 and T.871) and how a file carries a colour profile (ICC.1, annex B). */
class PagePictureTest {
    private val name = "ICC_PROFILE\u0000"

    @Test
    fun `the colour profile is put together from its parts`() {
        val long = "x".repeat(300)
        val jpeg = jpegWith("$name\u0001\u0002$long", "$name\u0002\u0002end")

        assertEquals(long + "end", colourProfile(jpeg)?.toString(Charsets.ISO_8859_1))
    }

    @Test
    fun `a file without a colour profile, or cut short, gives none`() {
        assertNull(colourProfile(jpegWith()))
        assertNull(colourProfile(jpegWith("MPF\u0000 something else, and long enough")))
        assertNull(colourProfile(jpegWith("$name\u0001\u0001")))
        assertNull(colourProfile(byteArrayOf(-1, -40)))
        assertNull(colourProfile(byteArrayOf()))
    }

    @Test
    fun `a file cut inside its profile gives what is there`() {
        val whole = jpegWith("$name\u0001\u0001colours")
        val cut = whole.copyOf(20 + 4 + 14 + 3)

        assertEquals("col", colourProfile(cut)?.toString(Charsets.ISO_8859_1))
    }

    @Test
    fun `a file says how many dots an inch it has, and is otherwise the same`() {
        val jpeg = jpegWith("$name\u0001\u0001colours")
        val told = jpeg.atDotsPerInch(300)

        // The unit is inches (1), and 300 is 1 times 256 and 44, across and down.
        assertEquals(listOf<Byte>(1, 1, 44, 1, 44), told.slice(13..17))
        assertArrayEquals(jpeg.copyOf(13), told.copyOf(13))
        assertArrayEquals(jpeg.drop(18).toByteArray(), told.drop(18).toByteArray())
        assertEquals(0, jpeg[13], "the one given is left alone")
    }

    @Test
    fun `a file that begins another way is left alone`() {
        val other = ByteArray(40) { 7 }
        assertSame(other, other.atDotsPerInch(300))
        val short = byteArrayOf(-1, -40)
        assertSame(short, short.atDotsPerInch(300))
    }

    @Test
    fun `an exact picture unpacks to the same dots, row by row`() {
        val rows = listOf(intArrayOf(0x112233, 0xFFFFFF), intArrayOf(0x000000, 0x80FF01))
        val picture = PagePicture.exact(PageSize(2, 2)) { rows[it] }

        val dots = InflaterInputStream(picture.bytes.inputStream()).readBytes().map { it.toInt() and 0xFF }
        assertEquals(listOf(0x11, 0x22, 0x33, 255, 255, 255, 0, 0, 0, 0x80, 0xFF, 0x01), dots)
    }
}
