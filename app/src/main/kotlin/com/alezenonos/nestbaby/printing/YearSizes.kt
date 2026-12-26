package com.alezenonos.nestbaby.printing

import kotlin.math.roundToInt

/** Points in a thousandth of an inch. */
private const val POINTS_PER_MIL = 0.072f

/** Smaller words than this are hard to read; memories print no smaller. */
private const val LEAST_POINTS = 8f

/** How high the smallest words on the page of the first year are on paper of this size, in points. */
private fun StudioSize.smallestWords() = SMALL * yearScale(paperOf(PageSize(width, height), 0f)) * POINTS_PER_MIL

/** What a studio gets of the first year on a page of this [size], or before one is typed. */
fun yearStudioText(size: StudioSize?): String {
    if (size == null) return "One page."
    val usual = size.sharpness == DOTS_PER_INCH
    val seen = if (usual) "as studios ask" else "for paper seen from further away"
    val words = size.smallestWords()
    val warning =
        "The smallest words will be about ${words.roundToInt()} points high, which is hard to read. " +
            "On A4 they are ${StudioSize.A4.smallestWords().roundToInt()}."
    return listOfNotNull(
        "One page, at ${size.sharpness} dots an inch, $seen.",
        warning.takeIf { words < LEAST_POINTS },
    ).joinToString(" ")
}

/**
 * Whether the small copy of a photo is enough for the page of the first year in this [size]: its place is at most 7 cm
 * across on A4, which the copy fills, and is no larger on smaller pages.
 */
fun smallPhotoFillsYear(size: StudioSize): Boolean {
    val (here, onA4) = listOf(size, StudioSize.A4).map { yearScale(paperOf(it.page, 0f)) }
    return here <= onA4
}
