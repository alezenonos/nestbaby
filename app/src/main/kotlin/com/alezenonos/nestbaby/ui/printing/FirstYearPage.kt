package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.printing.Block
import com.alezenonos.nestbaby.printing.Box
import com.alezenonos.nestbaby.printing.FirstYear
import com.alezenonos.nestbaby.printing.Measured
import com.alezenonos.nestbaby.printing.Paper
import com.alezenonos.nestbaby.printing.Type
import com.alezenonos.nestbaby.printing.YEAR_ACROSS
import com.alezenonos.nestbaby.printing.YEAR_DOWN
import com.alezenonos.nestbaby.printing.YearColour
import com.alezenonos.nestbaby.printing.onPaper
import com.alezenonos.nestbaby.printing.planYear
import com.alezenonos.nestbaby.printing.yearScale
import com.alezenonos.nestbaby.ui.theme.FeedTint
import com.alezenonos.nestbaby.ui.theme.Ink
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.NappyTint
import com.alezenonos.nestbaby.ui.theme.Tint

private const val CORNER = 20f

/** The [year] of the baby called [name] on one page of [paper], with a [photo] or without. */
internal class FirstYearPage(
    year: FirstYear,
    name: String,
    photo: PrintedPhoto?,
    private val paper: Paper,
) : PrintedPage {
    private val plan =
        planYear(year, name, photo?.shape) { text, type, width ->
            val laid = laid(text, type, width)
            Measured(laid.height.toFloat(), laid.getLineWidth(0), laid.getLineBaseline(0).toFloat(), laid.lineCount)
        }
    private val scale = yearScale(paper)

    override val photos = listOfNotNull(plan.photo?.let { box -> photo?.let { box.onPaper(paper) to it } })
    override val words = plan.parts.map { it.onPaper(paper) }

    override fun drawPhotos(
        canvas: Canvas,
        pictures: List<Bitmap>,
    ) {
        canvas.drawColor(android.graphics.Color.WHITE)
        photos.zip(pictures).forEach { (placed, picture) ->
            val place = placed.first.rect()
            val round = Path().apply { addRoundRect(place, CORNER * scale, CORNER * scale, Path.Direction.CW) }
            canvas.withClip(round) { drawBitmap(picture, null, place, Paint(Paint.FILTER_BITMAP_FLAG)) }
        }
    }

    override fun drawWords(
        canvas: Canvas,
        alone: Boolean,
    ) {
        if (alone) canvas.drawColor(android.graphics.Color.WHITE)
        val sheet = Box(0f, 0f, YEAR_ACROSS, YEAR_DOWN).onPaper(paper)
        canvas.withTranslation(sheet.left, sheet.top) {
            scale(scale, scale)
            strip(plan.flags, Festive.BIRTHDAY, Color.White)
            plan.blocks.forEach { block(it) }
            plan.words.forEach { words ->
                withTranslation(words.left, words.top) { laid(words.text, words.type, words.width).draw(this) }
            }
        }
    }
}

private fun Canvas.block(block: Block) {
    val box = block.box.rect()
    val whole = RectF(box).apply { if (block.flatBelow) bottom += block.round }
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color =
                block.colour.tint.background
                    .toArgb()
        }
    withClip(box) { drawRoundRect(whole, block.round, block.round, paint) }
}

/** The colour of a block, and that of words. */
private val YearColour.tint
    get() =
        when (this) {
            YearColour.INK -> plain(Ink)
            YearColour.MUTED -> plain(Muted)
            YearColour.LINE -> plain(Line)
            YearColour.STRONG -> plain(MemoryTint.foreground)
            YearColour.FEEDS -> FeedTint
            YearColour.NAPPIES, YearColour.FOODS -> NappyTint
            YearColour.NIGHTS -> MemoryTint
            // Told apart by people who see colours differently too, on white.
            YearColour.BREASTFEEDS -> plain(Color(0xFF008A7C))
            YearColour.BOTTLES -> plain(Color(0xFFC47A0C))
            YearColour.MEALS -> plain(Color(0xFF8A6CC8))
        }

private fun plain(colour: Color) = Tint(colour, colour)

private fun laid(
    text: String,
    type: Type,
    width: Float,
): StaticLayout {
    // Measured for any size, as the sheet grows to fit the paper.
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
    paint.color =
        type.colour.tint.foreground
            .toArgb()
    paint.textSize = type.size
    paint.typeface = if (type.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    return StaticLayout.Builder
        .obtain(text, 0, text.length, paint, width.toInt())
        .setAlignment(if (type.middle) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
        .build()
}

/** The one page of a baby's [year], with the first photo that could be had, if any. */
internal fun firstYearLayout(
    year: FirstYear,
    name: String,
): PageLayout =
    { memories, sheet ->
        listOf(FirstYearPage(year, name, memories.firstOrNull()?.photos?.firstOrNull(), sheet.paper))
    }
