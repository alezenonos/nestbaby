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
}
