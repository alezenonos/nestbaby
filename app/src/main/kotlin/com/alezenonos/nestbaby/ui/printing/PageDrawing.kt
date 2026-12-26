package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.ageAt
import com.alezenonos.nestbaby.logbook.longDateText
import com.alezenonos.nestbaby.printing.Box
import com.alezenonos.nestbaby.printing.Paper
import com.alezenonos.nestbaby.printing.PlannedPage
import com.alezenonos.nestbaby.printing.planPages
import com.alezenonos.nestbaby.printing.writtenBy
import com.alezenonos.nestbaby.ui.festive
import com.alezenonos.nestbaby.ui.theme.LightPalette
import com.alezenonos.nestbaby.ui.tint
import java.time.LocalDate

/** Whose memories print: the baby was [born] then, and [me] is the signed-in parent's own name. */
internal class PrintedFor(
    val born: LocalDate,
    val me: String?,
)

/** The [paper] to fill, on which a point of type is this many dots ([point]). */
internal class Sheet(
    val paper: Paper,
    private val point: Float,
) {
    /** Type of this [share] of the paper's shorter side, but large enough to read on small paper. */
    fun type(share: Float) = maxOf(paper.short * share, SMALLEST * point)
}

private const val SMALLEST = 8f

// Type as shares of the paper's shorter side: on A4 the title is 31 points and the note 18.
private const val TITLE = 0.052f
private const val AGE = 0.031f
private const val DATE = 0.027f
private const val NOTE = 0.031f
private const val WRITER = 0.025f

private const val NOTE_SPACING = 1.2f

/** A paragraph of the words, [gap] under the one before it. */
private class Paragraph(
    val layout: StaticLayout,
    val gap: Float,
) {
    /** The height of each line; the first one's has the gap over it. */
    val lines = List(layout.lineCount) { line(it) + if (it == 0) gap else 0f }

    private fun line(at: Int) = (layout.getLineBottom(at) - layout.getLineTop(at)).toFloat()
}

/** One memory to draw on [sheet]s of paper: its photos have these [shapes], width over height. */
internal class MemoryPages(
    private val memory: Memory,
    shapes: List<Float>,
    private val sheet: Sheet,
    private val about: PrintedFor,
) {
    // Paper is white whatever the screen looks like.
    private val look = LightPalette
    private val tint = memory.festive?.let(look::tint) ?: look.memory

    val pages: List<PlannedPage> =
        planPages(sheet.paper, shapes, memory.festive != null) { width ->
            paragraphs(width, onPanel = false).flatMap { it.lines }
        }

    /** Draws [page] of these pages; [photo] gives the picture at a place among the memory's photos. */
    fun draw(
        canvas: Canvas,
        page: PlannedPage,
        photo: (Int) -> Bitmap,
    ) {
        drawPhotos(canvas, page, photo)
        drawWords(canvas, page, alone = false)
    }

    /** Draws all of [page] but its words. */
    fun drawPhotos(
        canvas: Canvas,
        page: PlannedPage,
        photo: (Int) -> Bitmap,
    ) {
        canvas.drawColor(android.graphics.Color.WHITE)
        val panel = page.panel
        if (panel == null) {
            page.band?.let { band(canvas, it) }
        } else {
            val corner = sheet.paper.short * CORNER
            val round = Path().apply { addRoundRect(panel.rect(), corner, corner, Path.Direction.CW) }
            canvas.drawPath(round, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint.background.toArgb() })
            page.band?.let { canvas.withClip(round) { band(this, it) } }
        }
        page.photos.forEachIndexed { place, box ->
            canvas.drawBitmap(photo(place), null, box.rect(), Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }

    /** Where the words of [page] are, with a little room around them; null when it has none. */
    fun wordsBox(page: PlannedPage): Box? {
        if (page.lines.isEmpty()) return null
        val lines = paragraphs(page.wordsWidth, onPanel = page.panel != null).flatMap { it.lines }
        val around = sheet.paper.short * AROUND
        val down = lines.slice(page.lines).fold(0f, Float::plus)
        return Box(page.wordsLeft - around, page.wordsTop - around, page.wordsWidth + 2 * around, down + 2 * around)
    }

    private fun band(
        canvas: Canvas,
        box: Box,
    ) = canvas.strip(box, memory.festive, tint.background)

    /** Draws the words of [page]; [alone], in a picture of their own, on the colour they stand on. */
    fun drawWords(
        canvas: Canvas,
        page: PlannedPage,
        alone: Boolean,
    ) {
        if (alone) {
            canvas.drawColor(if (page.panel == null) android.graphics.Color.WHITE else tint.background.toArgb())
        }
        var line = 0
        var top = page.wordsTop
        paragraphs(page.wordsWidth, onPanel = page.panel != null).forEach { paragraph ->
            val here = paragraph.lines.indices.filter { line + it in page.lines }
            line += paragraph.lines.size
            if (here.isEmpty()) return@forEach
            if (here.first() == 0) top += paragraph.gap
            val layout = paragraph.layout
            val from = layout.getLineTop(here.first()).toFloat()
            val to = layout.getLineBottom(here.last()).toFloat()
            canvas.withTranslation(page.wordsLeft, top - from) {
                // The lines that are on other pages are cut off; whole paragraphs are not, so no accent is lost.
                if (here.size == paragraph.lines.size) {
                    layout.draw(this)
                } else {
                    withClip(0f, from, page.wordsWidth, to) { layout.draw(this) }
                }
            }
            top += to - from
        }
    }

    private fun paragraphs(
        width: Float,
        onPanel: Boolean,
    ): List<Paragraph> {
        val gap = sheet.paper.short * GAP
        val title = paragraph(memory.title, TITLE, if (onPanel) tint.foreground else look.ink, width, bold = true)
        val age = ageAt(about.born, memory.date)?.let { paragraph(it, AGE, tint.foreground, width, gap, bold = true) }
        val date = paragraph(longDateText(memory.date), DATE, look.muted, width, gap)
        val note = memory.note.takeIf { it.isNotEmpty() }?.let { paragraph(it, NOTE, look.ink, width, gap * 2) }
        val writer = memory.writtenBy(about.me)?.let { paragraph(it, WRITER, look.muted, width, gap * 2) }
        return listOfNotNull(title, age, date, note, writer)
    }

    @Suppress("LongParameterList") // What a paragraph is made of.
    private fun paragraph(
        text: String,
        share: Float,
        colour: Color,
        width: Float,
        gap: Float = 0f,
        bold: Boolean = false,
    ): Paragraph {
        val paint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colour.toArgb()
                textSize = sheet.type(share)
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        val layout =
            StaticLayout.Builder
                .obtain(text, 0, text.length, paint, width.toInt())
                .setLineSpacing(0f, if (share == NOTE && !bold) NOTE_SPACING else 1f)
                .build()
        return Paragraph(layout, gap)
    }

    private companion object {
        const val CORNER = 0.04f

        /** Between two lines that belong together; the note stands twice as far off. */
        const val GAP = 0.008f

        /** Accents may reach out of their line, but not as far as a photo, which is three times as far off. */
        const val AROUND = 0.01f
    }
}

internal fun Box.rect() = RectF(left, top, right, bottom)

/** Draws the decoration of [touch] into [box], on this [background]. */
internal fun Canvas.strip(
    box: Box,
    touch: Festive?,
    background: Color,
) = withTranslation(box.left, box.top) {
    val size = Size(box.width, box.height)
    CanvasDrawScope().draw(
        Density(1f),
        LayoutDirection.Ltr,
        androidx.compose.ui.graphics
            .Canvas(this),
        size,
    ) {
        drawRect(background)
        touch?.let { festive(it) }
    }
}

/** One of the [pages] of a memory with these [photos] that prints. */
private class MemoryPage(
    private val pages: MemoryPages,
    private val plan: PlannedPage,
    photos: List<PrintedPhoto>,
) : PrintedPage {
    // A page that carries on a long note has none.
    override val photos = plan.photos.zip(photos)
    override val words = listOfNotNull(pages.wordsBox(plan))

    override fun drawPhotos(
        canvas: Canvas,
        pictures: List<Bitmap>,
    ) = pages.drawPhotos(canvas, plan) { pictures[it] }

    override fun drawWords(
        canvas: Canvas,
        alone: Boolean,
    ) = pages.drawWords(canvas, plan, alone)
}

/** Each memory on a page of its own, or more when its note is long. */
internal fun memoryLayout(about: PrintedFor): PageLayout =
    { memories, sheet ->
        memories.flatMap { printed ->
            val pages = MemoryPages(printed.memory, printed.photos.map { it.shape }, sheet, about)
            pages.pages.map { MemoryPage(pages, it, printed.photos) }
        }
    }
