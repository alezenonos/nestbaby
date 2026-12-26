package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.logbook.axisSteps

private const val MOST = 3
private const val BETWEEN = 18f
private const val TILE = (YEAR_ROOM - 2 * BETWEEN) / MOST
private const val PAD = 22f
private const val PAD_DOWN = 14f
private const val INSIDE = TILE - 2 * PAD
private const val NUMBER = 48f
private const val TILE_ROUND = 24f

/** The numbers, up to three beside each other; four go two by two. */
internal fun tiles(
    totals: List<YearTotal>,
    ruler: Ruler,
): Part {
    val rows = totals.chunked(if (totals.size == 2 * 2) 2 else MOST).map { row -> row.map { it to tile(it, ruler) } }
    val heights = rows.map { row -> row.maxOf { (_, tile) -> tile.height } }
    val tops = heights.runningFold(0f) { top, height -> top + height + BETWEEN }
    val blocks = mutableListOf<Block>()
    val words = mutableListOf<Words>()
    rows.forEachIndexed { at, row ->
        val left = (YEAR_ACROSS - row.size * TILE - (row.size - 1) * BETWEEN) / 2
        row.forEachIndexed { place, (total, tile) ->
            val from = left + place * (TILE + BETWEEN)
            blocks += Block(Box(from, tops[at], TILE, heights[at]), total.about.colour, TILE_ROUND)
            words += tile.wordsAt(tops[at]).map { it.copy(left = from + PAD) }
        }
    }
    return Part(maxOf(0f, tops.last() - BETWEEN), words, blocks)
}

/** The words of one tile. */
private fun tile(
    total: YearTotal,
    ruler: Ruler,
): Part {
    val large = Type(NUMBER, total.about.colour, bold = true).fitting(total.number, INSIDE, ruler)
    val small = Type(LABEL, YearColour.INK)
    val under = PAD_DOWN + ruler(total.number, large, INSIDE).height
    val words =
        listOf(
            Words(total.number, large, 0f, PAD_DOWN, INSIDE),
            Words(total.label, small, 0f, under, INSIDE),
        )
    return Part(under + ruler(total.label, small, INSIDE).height + PAD_DOWN, words)
}

private val YearAbout.colour
    get() =
        when (this) {
            YearAbout.FEEDS -> YearColour.FEEDS
            YearAbout.NAPPIES -> YearColour.NAPPIES
            YearAbout.NIGHTS -> YearColour.NIGHTS
            YearAbout.FOODS -> YearColour.FOODS
        }

private val FeedKind.colour
    get() =
        when (this) {
            FeedKind.BREASTFEEDS -> YearColour.BREASTFEEDS
            FeedKind.BOTTLES -> YearColour.BOTTLES
            FeedKind.MEALS -> YearColour.MEALS
        }

/** The feeds in each month of life, each kind on top of the one before. */
internal class YearChart(
    private val months: List<Map<FeedKind, Int>>,
    private val ruler: Ruler,
) {
    private val kinds = FeedKind.entries.filter { kind -> months.any { kind in it } }

    /** Whether there is anything to show. */
    val any: Boolean = kinds.isNotEmpty()

    private val number = ruler("12", NUMBERS, PLOT).height
    private val keyTop = ruler(TITLE, TITLE_TYPE, YEAR_ROOM).height + SPACE

    /** The chart with bars that may be this [tall]; it takes no room when there is nothing to show. */
    fun part(tall: Float): Part {
        if (!any) return Part(0f)
        val floor = keyTop + ruler(kinds.first().label, KEY, YEAR_ROOM).height + ROOM_ON_TOP + tall
        val steps = axisSteps(0, months.maxOf { it.values.sum() }, 1)
        val each = tall / steps.last()
        val numbers = floor + SPACE / 2
        val under = Words("Month of life", MONTHS, YEAR_SIDE + AXIS, numbers + number, PLOT)
        val (keyWords, keyBlocks) = key()
        val words =
            listOf(Words(TITLE, TITLE_TYPE, YEAR_SIDE, 0f, YEAR_ROOM), under) + keyWords +
                steps.drop(1).map { Words("$it", NUMBERS, YEAR_SIDE, floor - it * each - RULE - number, AXIS) } +
                months.indices.map { Words("${it + 1}", MONTHS, YEAR_SIDE + AXIS + it * MONTH, numbers, MONTH) }
        val rules =
            steps.map { step ->
                val colour = if (step == 0) YearColour.MUTED else YearColour.LINE
                Block(Box(YEAR_SIDE, floor - step * each - RULE, YEAR_ROOM, RULE), colour)
            }
        val bars = months.flatMapIndexed { month, feeds -> bar(month, feeds, floor - RULE, each) }
        return Part(under.top + ruler(under.text, MONTHS, PLOT).height, words, rules + keyBlocks + bars)
    }

    /** What the colours mean: each kind's name after its colour. */
    private fun key(): Pair<List<Words>, List<Block>> {
        val named = kinds.map { it to ruler(it.label, KEY, YEAR_ROOM) }
        val lefts = named.runningFold(YEAR_SIDE) { from, (_, name) -> from + SWATCH + SPACE + name.width + APART_KEYS }
        val words =
            named.zip(lefts) { (kind, _), left ->
                Words(kind.label, KEY, left + SWATCH + SPACE, keyTop, YEAR_ROOM)
            }
        val blocks =
            named.zip(lefts) { (kind, name), left ->
                Block(Box(left, keyTop + (name.height - SWATCH) / 2, SWATCH, SWATCH), kind.colour, ROUND)
            }
        return words to blocks
    }

    /** The [feeds] of one [month] on this [floor], [each] of them so tall; a kind with very few still shows. */
    private fun bar(
        month: Int,
        feeds: Map<FeedKind, Int>,
        floor: Float,
        each: Float,
    ): List<Block> {
        val left = YEAR_SIDE + AXIS + month * MONTH + BESIDE / 2
        val here = kinds.filter { it in feeds }
        var from = floor
        return here.map { kind ->
            val bottom = if (kind == here.first()) from else from - APART
            val top = minOf(from - feeds.getValue(kind) * each, bottom - LEAST)
            from = top
            // Only the top of the bar is round.
            val round = if (kind == here.last()) ROUND else 0f
            Block(Box(left, top, MONTH - BESIDE, bottom - top), kind.colour, round, flatBelow = true)
        }
    }

    private companion object {
        const val TITLE = "Feeds month by month"
        val TITLE_TYPE = Type(size = 30f, YearColour.INK, bold = true)
        val KEY = Type(size = 19f, YearColour.INK)
        val NUMBERS = Type(SMALL, YearColour.MUTED)
        val MONTHS = Type(SMALL, YearColour.MUTED, middle = true)
        const val AXIS = 40f
        const val PLOT = YEAR_ROOM - AXIS
        const val MONTH = PLOT / 12
        const val BESIDE = 16f
        const val SPACE = 8f

        /** Between the key and the top line, whose number stands over it. */
        const val ROOM_ON_TOP = 32f
        const val RULE = 1.5f
        const val SWATCH = 17f
        const val APART_KEYS = 30f
        const val ROUND = 5f
        const val APART = 2.5f
        const val LEAST = 1.5f
    }
}
