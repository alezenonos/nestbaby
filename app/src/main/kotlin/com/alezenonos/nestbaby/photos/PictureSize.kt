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

    /** How many times smaller a reader that works by halves may read this and still give [longSide] or more. */
    fun halvesFor(longSide: Int): Int {
        var times = 1
        while (maxOf(width, height) / (times * 2) >= longSide) times *= 2
        return times
    }

    private fun scaled(
        side: Int,
        longSide: Int,
        longest: Int,
    ): Int = (side.toLong() * longSide / longest).toInt().coerceAtLeast(1)
}
