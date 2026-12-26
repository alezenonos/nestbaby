package com.alezenonos.nestbaby.printing

import kotlin.math.roundToInt

/** A place on a page, in dots from its top left corner. */
data class Box(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right get() = left + width
    val bottom get() = top + height
}

/** A page's size in dots. */
data class PageSize(
    val width: Int,
    val height: Int,
)

/** The paper to fill, in dots, with the [margin] kept empty on every side. */
data class Paper(
    val width: Float,
    val height: Float,
    val margin: Float,
) {
    /** The shorter side, which the type and the gaps grow with. */
    val short get() = minOf(width, height)
    val roomAcross get() = width - 2 * margin
    val roomDown get() = height - 2 * margin
}

/**
 * Where everything on one page goes: the festive [band], the [photos], the coloured [panel] behind words that stand
 * alone, and which [lines] of the words are on it, from [wordsLeft] and [wordsTop].
 */
data class PlannedPage(
    val lines: IntRange,
    val wordsLeft: Float,
    val wordsTop: Float,
    val wordsWidth: Float,
    val photos: List<Box> = emptyList(),
    val band: Box? = null,
    val panel: Box? = null,
)

/** What print studios ask for. */
const val DOTS_PER_INCH = 300
private const val PER_INCH = 1000f

/** A4's longer side at 300 dots an inch: a page takes memory, and larger paper is looked at from further away. */
private const val MOST_DOTS = 3508

/**
 * The size to draw paper of this [width] and [height], which Android gives in thousandths of an inch: at 300 dots an
 * inch, with a longer side of at most A4's.
 */
fun pageSize(
    width: Int,
    height: Int,
): PageSize {
    val scale = minOf(DOTS_PER_INCH / PER_INCH, MOST_DOTS.toFloat() / maxOf(width, height))
    return PageSize((width * scale).roundToInt(), (height * scale).roundToInt())
}

private const val MARGIN = 0.06f

/** A page of [size] to fill, of which the printer cannot reach the outer [unprintable] dots. */
fun paperOf(
    size: PageSize,
    unprintable: Float,
): Paper {
    val (width, height) = size.width.toFloat() to size.height.toFloat()
    return Paper(width, height, maxOf(minOf(width, height) * MARGIN, unprintable))
}

/** The festive strip's own shape, across by down. */
private const val BAND_SHAPE = 328f / 44

// Shares of the page's height that photos may take, which leave room for words under them.
private const val ONLY_PHOTO = 0.6f
private const val FIRST_OF_MORE = 0.42f
private const val OTHER_PHOTOS = 0.2f

/** How much of their size photos keep, tried in this order, so that a memory stays on one page if it can. */
private val GIVING_WAY = listOf(1f, 0.9f, 0.8f, 0.7f, 0.6f)

/** The least of the room across that words get, under a narrow photo. */
private const val NARROWEST_WORDS = 0.6f

// Shares of the paper's shorter side.
private const val GAP = 0.03f
private const val PANEL_PADDING = 0.07f

private const val PANEL_ACROSS = 0.8f

/** What fills a single page is a little above its middle, where it looks centred. */
private const val REST_ABOVE = 0.4f

/**
 * One memory's pages on [paper]: its [photos] whole, each given by its shape (width over height), under a [festive]
 * strip if it has one, then its words. Words that do not fit carry on to more pages. [measure] gives the height of
 * each line of the words when they are this wide.
 */
fun planPages(
    paper: Paper,
    photos: List<Float>,
    festive: Boolean,
    measure: (width: Float) -> List<Float>,
): List<PlannedPage> =
    if (photos.isEmpty()) {
        onPanel(paper, festive, measure) ?: wordsOnly(paper, festive, measure(paper.roomAcross))
    } else {
        val plans = GIVING_WAY.asSequence().map { underPhotos(paper, photos, festive, it, measure) }
        plans.firstOrNull { it.size == 1 } ?: plans.first()
    }

/** The words under the photos, which are this [share] of the size they may have. */
private fun underPhotos(
    paper: Paper,
    shapes: List<Float>,
    festive: Boolean,
    share: Float,
    measure: (width: Float) -> List<Float>,
): List<PlannedPage> {
    val gap = paper.short * GAP
    val most = share * paper.height * if (shapes.size == 1) ONLY_PHOTO else FIRST_OF_MORE
    val across = minOf(paper.roomAcross, most * shapes.first())
    val column = maxOf(across, paper.roomAcross * NARROWEST_WORDS)
    val left = (paper.width - across) / 2
    val band = if (festive) Box(left, 0f, across, across / BAND_SHAPE) else null
    val first = Box(left, band?.bottom ?: 0f, across, across / shapes.first())
    val pictures = listOf(first) + rowUnder(first, shapes.drop(1), column, share * paper.height * OTHER_PHOTOS, gap)
    val top = pictures.last().bottom + gap
    val lines = measure(column)
    val room = paper.roomDown - top
    val lower = paper.margin + maxOf(0f, room - lines.sum()) * REST_ABOVE
    val start =
        PlannedPage(
            lines = lines.fitting(0, room),
            wordsLeft = (paper.width - column) / 2,
            wordsTop = lower + top,
            wordsWidth = column,
            photos = pictures.map { it.copy(top = it.top + lower) },
            band = band?.copy(top = lower),
        )
    return start.andMore(paper, lines)
}

/** The other photos side by side at one height, whole, in the middle under [first], a [gap] apart. */
private fun rowUnder(
    first: Box,
    shapes: List<Float>,
    column: Float,
    tallest: Float,
    gap: Float,
): List<Box> {
    if (shapes.isEmpty()) return emptyList()
    val gaps = gap * (shapes.size - 1)
    val height = minOf(tallest, (column - gaps) / shapes.sum())
    var left = first.left + (first.width - height * shapes.sum() - gaps) / 2
    return shapes.map { shape ->
        Box(left, first.bottom + gap, height * shape, height).also { left = it.right + gap }
    }
}

/** Words alone on a coloured panel in the middle of the page; null when they do not fit on one. */
private fun onPanel(
    paper: Paper,
    festive: Boolean,
    measure: (width: Float) -> List<Float>,
): List<PlannedPage>? {
    val across = paper.roomAcross * PANEL_ACROSS
    val padding = paper.short * PANEL_PADDING
    val band = if (festive) across / BAND_SHAPE else 0f
    val words = across - 2 * padding
    val lines = measure(words)
    val down = band + lines.sum() + 2 * padding
    if (down > paper.roomDown) return null
    val panel = Box((paper.width - across) / 2, (paper.height - down) / 2, across, down)
    val page =
        PlannedPage(
            lines = lines.indices,
            wordsLeft = panel.left + padding,
            wordsTop = panel.top + band + padding,
            wordsWidth = words,
            band = panel.copy(height = band).takeIf { festive },
            panel = panel,
        )
    return listOf(page)
}

private fun wordsOnly(
    paper: Paper,
    festive: Boolean,
    lines: List<Float>,
): List<PlannedPage> {
    val across = paper.roomAcross
    val band = if (festive) Box(paper.margin, paper.margin, across, across / BAND_SHAPE) else null
    val top = band?.let { it.bottom + paper.short * GAP } ?: paper.margin
    val room = paper.height - paper.margin - top
    return PlannedPage(lines.fitting(0, room), paper.margin, top, across, band = band).andMore(paper, lines)
}

/** This page, and as many more as the rest of its [lines] take. */
private fun PlannedPage.andMore(
    paper: Paper,
    lines: List<Float>,
): List<PlannedPage> {
    val pages = mutableListOf(this)
    var next = this.lines.last + 1
    while (next < lines.size) {
        val fits = lines.fitting(next, paper.roomDown)
        // A line taller than the page still has to go somewhere.
        val taken = if (fits.isEmpty()) next..next else fits
        pages += PlannedPage(taken, wordsLeft, paper.margin, wordsWidth)
        next = taken.last + 1
    }
    return pages
}

/** The lines of these heights that fit in [room], counting from the one at [from]. */
private fun List<Float>.fitting(
    from: Int,
    room: Float,
): IntRange {
    var left = room
    var next = from
    while (next < size && this[next] <= left) left -= this[next++]
    return from until next
}
