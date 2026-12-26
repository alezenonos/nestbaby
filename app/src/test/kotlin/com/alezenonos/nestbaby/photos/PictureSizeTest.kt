package com.alezenonos.nestbaby.photos

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PictureSizeTest {
    @Test
    fun `a picture is made to fit its longest side and keeps its shape`() {
        assertEquals(PictureSize(2048, 1536), PictureSize(4000, 3000).within(2048))
        assertEquals(PictureSize(360, 480), PictureSize(3000, 4000).within(480))
    }

    @Test
    fun `a small picture is left as it is, and a very thin one keeps a pixel`() {
        assertEquals(PictureSize(300, 200), PictureSize(300, 200).within(480))
        assertEquals(PictureSize(480, 480), PictureSize(480, 480).within(480))
        assertEquals(PictureSize(480, 1), PictureSize(10_000, 3).within(480))
    }

    @Test
    fun `a photo is kept as large as phones usually take it, and only a larger one is made smaller`() {
        val full = PhotoSize.FULL.longSide
        // 12 and 24 megapixels, what phones save by themselves.
        assertEquals(PictureSize(4080, 3060), PictureSize(4080, 3060).within(full))
        assertEquals(PictureSize(4284, 5712), PictureSize(4284, 5712).within(full))
        assertEquals(PictureSize(6000, 4500), PictureSize(8160, 6120).within(full))
    }

    @Test
    fun `a picture is read by halves, down to the last size that is still large enough`() {
        assertEquals(1, PictureSize(4000, 3000).halvesFor(2001))
        assertEquals(2, PictureSize(4000, 3000).halvesFor(2000))
        assertEquals(4, PictureSize(3000, 4000).halvesFor(1000))
        assertEquals(1, PictureSize(960, 720).halvesFor(2000), "a small one is not made larger")
        assertEquals(1, PictureSize(1, 1).halvesFor(1))
    }
}
