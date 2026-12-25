package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.logbook.parseAmount
import com.alezenonos.nestbaby.logbook.plural
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val MILS_PER_MM = 1000 / 25.4

private fun mils(millimetres: Int) = (millimetres * MILS_PER_MM).toInt()

/** What studios cut off each side, in thousandths of an inch: 3 mm, which most of them ask for. */
val BLEED = mils(3)

/**
 * A page size to order from a studio, [across] by [down] in millimetres, called [label] on the screen and [file] in the
 * names of files.
 */
data class StudioSize(
    val label: String,
    val file: String,
    private val across: Int,
    private val down: Int,
) {
    /** In thousandths of an inch, as Android gives paper. */
    val width get() = mils(across)
    val height get() = mils(down)

    /** The most dots an inch, up to what studios ask for, that a phone has memory to draw. */
    private val dots get() = minOf(DOTS_PER_INCH.toFloat(), sqrt(MOST_DOTS / (width / PER_INCH) / (height / PER_INCH)))

    /** What to draw it at. */
    val page get() = PageSize((width * dots / PER_INCH).roundToInt(), (height * dots / PER_INCH).roundToInt())

    /** Dots an inch, to say to a parent. */
    val sharpness get() = dots.roundToInt()

    companion object {
        val CARD = StudioSize("10 × 15 cm", "card", across = 100, down = 150)
        val A5 = StudioSize("A5", "a5", across = 148, down = 210)
        val A4 = StudioSize("A4", "a4", across = 210, down = 297)
        val A3 = StudioSize("A3", "a3", across = 297, down = 420)
        val SQUARE = StudioSize("20 × 20 cm", "square", across = 200, down = 200)
        val LARGE_SQUARE = StudioSize("30 × 30 cm", "large-square", across = 300, down = 300)

        /** The ones to pick without typing. */
        val STANDARD = listOf(CARD, A5, A4, A3, SQUARE, LARGE_SQUARE)

        /** What fits in memory: A3 at 300 dots an inch, 70 MB. */
        private const val MOST_DOTS = 17_500_000f
        private const val PER_INCH = 1000f

        /** From a small card to the largest posters and canvases, in millimetres. */
        private val SIDES = 50..1500

        /** The size with these typed sides in centimetres; null when either is no side a page can have. */
        fun other(
            across: String,
            down: String,
        ): StudioSize? {
            val (width, height) = listOfNotNull(side(across), side(down)).takeIf { it.size == 2 } ?: return null
            val (wide, high) = centimetres(width) to centimetres(height)
            return StudioSize("$wide × $high cm", "${wide}x${high}cm", width, height)
        }

        /** The side [typed] in centimetres, with a point or a comma, in millimetres; null when no page can have it. */
        fun side(typed: String): Int? =
            parseAmount(typed)
                ?.let { BigDecimal(it).movePointRight(1).setScale(0, RoundingMode.HALF_UP) }
                ?.takeIf { it >= BigDecimal(SIDES.first) && it <= BigDecimal(SIDES.last) }
                ?.toInt()

        /** "20.3" or "30". */
        private fun centimetres(side: Int) = BigDecimal.valueOf(side.toLong(), 1).stripTrailingZeros().toPlainString()
    }
}

/** What so many [memories] become on pages of this [size], or before one is typed. */
fun studioPagesText(
    memories: Int,
    size: StudioSize?,
): String {
    val pages = "${memoriesText(memories)}, one a page"
    return when {
        size == null -> "$pages."
        size.sharpness == DOTS_PER_INCH -> "$pages, at $DOTS_PER_INCH dots an inch, as studios ask."
        else ->
            "$pages, at ${size.sharpness} dots an inch, for paper seen from further away. " +
                "Smaller photos may look soft at this size."
    }
}

/** What prints: chosen [MEMORIES], one a page, or the one page of the [FIRST_YEAR]. */
enum class PrintKind(
    val file: String,
) {
    MEMORIES("memories"),
    FIRST_YEAR("first-year"),
}

/** What the studio gets: one [BOOK] file with every page and room to cut, or [PICTURES], one for each page. */
enum class StudioKind(
    val label: String,
) {
    BOOK("PDF, for a book"),
    PICTURES("Pictures, for a photo lab"),
}

/** The name of the folder for the pictures of [what] in this [size]. */
fun studioFolderName(
    size: StudioSize,
    what: PrintKind = PrintKind.MEMORIES,
): String = "nestbaby-${what.file}-${size.file}"

/** The name of the file of [what] in this [size], or of the picture of page [number] when there is one for each. */
fun studioFileName(
    size: StudioSize,
    number: Int? = null,
    what: PrintKind = PrintKind.MEMORIES,
): String {
    val base = studioFolderName(size, what)
    return if (number == null) "$base.pdf" else "$base-${number.toString().padStart(DIGITS, '0')}.jpg"
}

/** Enough for the pictures to stay in order in a list of names. */
private const val DIGITS = 3

/**
 * What to ask before making pages without so many photos ([without]), or with some of which this phone has only the
 * [small] copy, which would be found out from the paid print.
 */
fun studioQuestion(
    without: Int,
    small: Int,
): String {
    val here = if (small == 1) "is here only as a small copy" else "are here only as small copies"
    val blurry = "${plural(small.toLong(), "photo")} $here and will look blurry."
    return when {
        small == 0 -> missingQuestion(without, "Save")
        without == 0 -> "$blurry Save anyway?"
        else -> "$blurry ${missingQuestion(without, "Save")}"
    }
}

/** "57 pages saved". */
fun pagesSaved(count: Int): String = "${plural(count.toLong(), "page")} saved"
