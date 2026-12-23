package com.alezenonos.nestbaby.photos

/** A picture's size in pixels. */
data class PictureSize(
    val width: Int,
    val height: Int,
) {
    /** This size made smaller, never larger, so that neither side is longer than [longSide]. */
    fun within(longSide: Int): PictureSize {
        val longest = maxOf(width, height)
        if (longest <= longSide) return this
        return PictureSize(scaled(width, longSide, longest), scaled(height, longSide, longest))
    }

    private fun scaled(
        side: Int,
        longSide: Int,
        longest: Int,
    ): Int = (side.toLong() * longSide / longest).toInt().coerceAtLeast(1)
}
