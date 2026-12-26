package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.logbook.GrowthMeasure

// The page is laid out on a sheet of A4's shape, 1000 units across, that grows to fit the paper.

/** The sheet's size, and what is kept empty at its sides, and at its top and bottom. */
const val YEAR_ACROSS = 1000f
const val YEAR_DOWN = 1414f
const val YEAR_SIDE = 90f
const val YEAR_TOP = 60f
internal const val YEAR_ROOM = YEAR_ACROSS - 2 * YEAR_SIDE

/** How much the sheet grows to fit [paper] with nothing outside the paper's margin. */
fun yearScale(paper: Paper): Float =
    minOf(paper.width / YEAR_ACROSS, paper.roomAcross / YEAR_ROOM, paper.roomDown / (YEAR_DOWN - 2 * YEAR_TOP))

/** This place on the sheet as one on [paper], in the middle of which the sheet is. */
fun Box.onPaper(paper: Paper): Box {
    val scale = yearScale(paper)
    val across = (paper.width - YEAR_ACROSS * scale) / 2 + left * scale
    val down = (paper.height - YEAR_DOWN * scale) / 2 + top * scale
    return Box(across, down, width * scale, height * scale)
}

/** The colours on the page: of its words, of what a number is about, and of the kinds of feed. */
enum class YearColour { INK, MUTED, LINE, STRONG, FEEDS, NAPPIES, NIGHTS, FOODS, BREASTFEEDS, BOTTLES, MEALS }

/** How words look; [middle] puts them in the middle of their width. */
data class Type(
    val size: Float,
    val colour: YearColour,
    val bold: Boolean = false,
    val middle: Boolean = false,
)

/** [text] on the page, broken into lines where it is wider than [width]. */
data class Words(
    val text: String,
    val type: Type,
    val left: Float,
    val top: Float,
    val width: Float,
)

/** A [box] full of one [colour], with corners this [round]; those at the bottom are not when it is [flatBelow]. */
data class Block(
    val box: Box,
    val colour: YearColour,
    val round: Float = 0f,
    val flatBelow: Boolean = false,
)

/** What words take: their [height], the [width] and the [base] of the first line, and how many [lines]. */
data class Measured(
    val height: Float,
    val width: Float,
    val base: Float,
    val lines: Int,
)

/** Measures words of a type in a width, as the page will draw them. */
typealias Ruler = (text: String, type: Type, width: Float) -> Measured

/**
 * Where everything on the page goes: the [flags], the [photo], the [blocks] and the [words] over them. The [parts] hold
 * all but the photo.
 */
data class YearPlan(
    val flags: Box,
    val photo: Box?,
    val blocks: List<Block>,
    val words: List<Words>,
    val parts: List<Box>,
)

/** One part of the page, as if the page began with it. */
internal class Part(
    val height: Float,
    val words: List<Words> = emptyList(),
    val blocks: List<Block> = emptyList(),
) {
    fun wordsAt(top: Float) = words.map { it.copy(top = it.top + top) }

    fun blocksAt(top: Float) = blocks.map { it.copy(box = it.box.copy(top = it.box.top + top)) }
}

// Type sizes: 17 units are 10 points on A4, the smallest on the page.
internal const val SMALL = 17f
internal const val LABEL = 20f

private const val GAP = 28f
private const val WIDEST_GAP = 70f
private const val LEAST_PLOT = 150f
private const val MOST_PLOT = 260f

/** A page with little on it sits a little above the middle, where it looks centred. */
private const val REST_ABOVE = 0.4f

/** Accents may reach out of their line, but not into the next part. */
private const val AROUND = 8f

/**
 * The page of this [year] of the baby called [name], with a photo of this [shape], width over height, or without one.
 * What is missing leaves no hole: the other parts move up, and the chart takes the room that is left.
 */
fun planYear(
    year: FirstYear,
    name: String,
    shape: Float?,
    ruler: Ruler,
): YearPlan {
    val header = header(name, year.dates, ruler)
    val middle = YearMiddle(year.growth, shape, ruler)
    val tiles = tiles(year.totals, ruler)
    val chart = YearChart(year.months, ruler)
    val footer = footer(year.counted, ruler)

    val heights = listOf(header.height, middle.height, tiles.height, chart.part(0f).height, footer.height)
    val spare = YEAR_DOWN - 2 * YEAR_TOP - heights.sum()
    val gaps = heights.count { it > 0 } - 1
    val plot = if (chart.any) (spare - gaps * GAP).coerceIn(LEAST_PLOT, MOST_PLOT) else 0f
    val gap = ((spare - plot) / gaps).coerceAtMost(WIDEST_GAP)
    val start = YEAR_TOP + (spare - plot - gaps * gap) * REST_ABOVE

    val parts = listOf(header, middle.growth, tiles, chart.part(plot), footer)
    val room = listOf(header.height, middle.height, tiles.height, parts[CHART].height, footer.height)
    val tops = room.runningFold(start) { top, height -> if (height > 0) top + height + gap else top }
    val placed = parts.zip(tops)
    val end = tops[parts.lastIndex] + footer.height
    return YearPlan(
        flags = FLAGS.copy(top = start),
        photo = middle.photo?.let { it.copy(top = it.top + tops[1]) },
        blocks = placed.flatMap { (part, top) -> part.blocksAt(top) },
        words = placed.flatMap { (part, top) -> part.wordsAt(top) },
        parts =
            listOfNotNull(
                Box(YEAR_SIDE, start, YEAR_ROOM, header.height),
                middle.growthBox?.let { it.copy(top = it.top + tops[1]) },
                Box(YEAR_SIDE, tops[2], YEAR_ROOM, end - tops[2]),
            ).map { Box(it.left - AROUND, it.top - AROUND, it.width + 2 * AROUND, it.height + 2 * AROUND) },
    )
}

private const val CHART = 3

private const val FLAGS_ACROSS = 700f
private const val FLAGS_DOWN = 94f
private const val UNDER_TITLE = 6f
private val FLAGS = Box((YEAR_ACROSS - FLAGS_ACROSS) / 2, 0f, FLAGS_ACROSS, FLAGS_DOWN)
private val TITLE = Type(size = 72f, YearColour.INK, bold = true, middle = true)
private val DATES = Type(size = 23f, YearColour.MUTED, middle = true)

/** The title and the dates, with room for the flags over them. */
private fun header(
    name: String,
    dates: String,
    ruler: Ruler,
): Part {
    val title = firstYearTitle(name)
    val type = TITLE.fitting(title, YEAR_ROOM, ruler)
    val under = FLAGS_DOWN + ruler(title, type, YEAR_ROOM).height + UNDER_TITLE
    val words =
        listOf(
            Words(title, type, YEAR_SIDE, FLAGS_DOWN, YEAR_ROOM),
            Words(dates, DATES, YEAR_SIDE, under, YEAR_ROOM),
        )
    return Part(under + ruler(dates, DATES, YEAR_ROOM).height, words)
}

private fun footer(
    counted: String,
    ruler: Ruler,
): Part {
    val type = Type(SMALL, YearColour.MUTED, middle = true)
    val words = Words(counted, type, YEAR_SIDE, 0f, YEAR_ROOM)
    return Part(ruler(counted, type, YEAR_ROOM).height, listOf(words))
}

private const val SMALLER = 0.9f
private const val TRIES = 12

/** This type, made smaller until [text] is on one line in this [width]. */
internal fun Type.fitting(
    text: String,
    width: Float,
    ruler: Ruler,
): Type {
    val tried = generateSequence(this) { it.copy(size = it.size * SMALLER) }.take(TRIES)
    return tried.firstOrNull { ruler(text, it, width).lines == 1 } ?: tried.last()
}

/** The photo and, beside it, how the baby grew. */
private class YearMiddle(
    grown: List<Grown>,
    shape: Float?,
    ruler: Ruler,
) {
    private val frame = shape?.let { frame(it) }
    private val left = if (frame == null) (YEAR_ACROSS - GROWN_ALONE) / 2 else YEAR_SIDE + frame.width + BESIDE
    private val lines = grown.map { grownLine(it, left, ruler) }
    private val down = lines.map { it.height }.sum() + GROWN_GAP * maxOf(0, lines.size - 1)
    val height = maxOf(frame?.height ?: 0f, down)
    private val top = (height - down) / 2

    val growth =
        Part(
            height,
            lines.flatMapIndexed { place, line -> line.wordsAt(top + place * (line.height + GROWN_GAP)) },
        )
    val growthBox = Box(left, top, YEAR_SIDE + YEAR_ROOM - left, down).takeIf { lines.isNotEmpty() }
    val photo =
        frame?.let {
            val from = if (lines.isEmpty()) (YEAR_ACROSS - it.width) / 2 else YEAR_SIDE
            it.copy(left = from, top = (height - it.height) / 2)
        }

    private companion object {
        const val WIDEST_PHOTO = 340f
        const val TALLEST_PHOTO = 300f
        const val BESIDE = 50f
        const val GROWN_ALONE = 440f
        const val GROWN_GAP = 18f

        /** The photo whole, as large as it may be. */
        fun frame(shape: Float): Box {
            val height = minOf(TALLEST_PHOTO, WIDEST_PHOTO / shape)
            return Box(0f, 0f, height * shape, height)
        }
    }
}

private const val BETWEEN = 13f
private const val WIDE = 460f
private val NAME = Type(LABEL, YearColour.INK, bold = true)
private val WHEN = Type(SMALL, YearColour.MUTED)
private val FIRST = Type(size = 34f, YearColour.INK, bold = true)
private val TO = Type(LABEL, YearColour.MUTED)
private val LAST = Type(size = 50f, YearColour.STRONG, bold = true)

/** What was measured and when, and "2.65 kg to 10.38 kg" under it. */
private fun grownLine(
    grown: Grown,
    left: Float,
    ruler: Ruler,
): Part {
    val name = if (grown.measure == GrowthMeasure.LENGTH) "Height" else grown.measure.label
    val values = listOfNotNull(grown.first?.let { it to FIRST }, grown.first?.let { "to" to TO }, grown.last to LAST)
    val under = ruler(name, NAME, WIDE).height
    return Part(
        under + ruler(grown.last, LAST, WIDE).height,
        inLine(listOf(name to NAME, grown.dates to WHEN), left, 0f, ruler) + inLine(values, left, under, ruler),
    )
}

/** These words after each other from [left], on one line under [top] whatever their size. */
private fun inLine(
    words: List<Pair<String, Type>>,
    left: Float,
    top: Float,
    ruler: Ruler,
): List<Words> {
    val measured = words.map { (text, type) -> ruler(text, type, WIDE) }
    val base = measured.maxOf { it.base }
    val lefts = measured.runningFold(left) { from, one -> from + one.width + BETWEEN }
    return words.mapIndexed { place, (text, type) ->
        Words(text, type, lefts[place], top + base - measured[place].base, WIDE)
    }
}
