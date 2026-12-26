package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.printing.PageSize
import com.alezenonos.nestbaby.printing.PrintChoice
import com.alezenonos.nestbaby.printing.StudioKind
import com.alezenonos.nestbaby.printing.StudioSize
import com.alezenonos.nestbaby.printing.pageSize
import com.alezenonos.nestbaby.printing.paperOf
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.Header
import com.alezenonos.nestbaby.ui.PhotoArt
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.ShownPhotos
import com.alezenonos.nestbaby.ui.Tab
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate
import java.time.LocalDateTime

private val born = LocalDate.of(2025, 12, 14)
private val beach = Memory("First time at the beach", LocalDate.of(2026, 12, 15), "Sam", "Sand everywhere.", id = "beach")
private val tree =
    Memory("The tree is up", LocalDate.of(2026, 12, 6), YOU, "Hello, lights.", id = "tree", festive = Festive.CHRISTMAS)
private val word = Memory("First word", LocalDate.of(2026, 12, 2), YOU, "\"Mama\", twice, to the cat.", id = "word")
private val cake =
    Memory("Πρώτα γενέθλια 🎂", LocalDate.of(2026, 12, 14), YOU, "Ό,τι κι αν έγινε, έφαγε κέικ. Très bien ! 🎉", id = "cake", festive = Festive.BIRTHDAY)
private val long =
    Memory("A long night", LocalDate.of(2026, 3, 2), "Sam", List(34) { "Line ${it + 1}: she woke, she ate, she slept, and we did it all again." }.joinToString("\n"), id = "long")

/** A picture of this shape with a dark frame, so that any cut edge shows. */
internal fun picture(
    width: Int,
    height: Int,
): Bitmap =
    createBitmap(width, height).also { bitmap ->
        val canvas = Canvas(bitmap)
        val (across, down) = width.toFloat() to height.toFloat()
        val sky = LinearGradient(0f, 0f, 0f, down, 0xFF8EC5E8.toInt(), 0xFFF2DFB3.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, across, down, Paint().apply { shader = sky })
        val frame = Paint().apply { style = Paint.Style.STROKE; strokeWidth = across / 20 }
        canvas.drawRect(0f, 0f, across, down, frame)
    }

/** The sheets [memory] prints on, on paper of this size in thousandths of an inch, as the print draws them. */
private fun sheets(
    memory: Memory,
    pictures: List<Bitmap>,
    paper: Pair<Int, Int> = A4,
): List<Bitmap> {
    val full: PageSize = pageSize(paper.first, paper.second)
    // A third of the print's own size, which is enough to compare.
    val size = PageSize(full.width / SMALLER, full.height / SMALLER)
    val sheet = Sheet(paperOf(size, 0f), point = size.width * 1000f / paper.first / 72)
    val drawn = MemoryPages(memory, pictures.map { it.width.toFloat() / it.height }, sheet, PrintedFor(born, "Alex"))
    return drawn.pages.map { page ->
        createBitmap(size.width, size.height).also { drawn.draw(Canvas(it), page) { at -> pictures[at] } }
    }
}

internal val A4 = 8270 to 11690
internal val CARD = 3940 to 5910
private const val SMALLER = 3

@Composable
private fun Sheets(vararg sheets: List<Bitmap>) =
    Row(
        Modifier.background(Color.LightGray).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        sheets.flatMap { it }.forEach {
            val sheet = Modifier.width(400.dp).border(1.dp, Color.Gray)
            Image(it.asImageBitmap(), contentDescription = null, sheet, contentScale = ContentScale.FillWidth)
        }
    }

/** Design, One memory a page: a tall photo, a wide one and three, each whole, with the words under them. */
@PreviewTest
@Preview(widthDp = 1250, heightDp = 600)
@Composable
fun PrintedPhotosScreenshot() =
    Sheets(
        sheets(beach, listOf(picture(900, 1200))),
        sheets(tree, listOf(picture(1200, 900))),
        sheets(beach, listOf(picture(1200, 900), picture(900, 1200), picture(1200, 900))),
    )

/** Design: words alone sit on their colour; Greek, French and emoji print. */
@PreviewTest
@Preview(widthDp = 840, heightDp = 600)
@Composable
fun PrintedWordsScreenshot() = Sheets(sheets(word, emptyList()), sheets(cake, emptyList()))

/** Design: a long note carries on to a second sheet, and no line is lost or cut. */
@PreviewTest
@Preview(widthDp = 1250, heightDp = 600)
@Composable
fun PrintedLongNoteScreenshot() = Sheets(sheets(long, listOf(picture(1200, 900))), sheets(long, emptyList()))

/** Design: the page fits itself to small photo paper, upright and on its side. */
@PreviewTest
@Preview(widthDp = 840, heightDp = 650)
@Composable
fun PrintedSmallPaperScreenshot() =
    Sheets(
        sheets(tree, listOf(picture(900, 1200)), CARD),
        sheets(tree, listOf(picture(900, 1200)), CARD.second to CARD.first),
    )

private val sky = Brush.verticalGradient(listOf(Color(0xFF8EC5E8), Color(0xFFF2DFB3)))
private val art = PhotoArt({ _, _, modifier -> Box(modifier.background(sky)) }, { _, _ -> }, { _, _ -> }, { _, _ -> })
private val memories = listOf(beach, cake, tree, word, long)
private val photos = ShownPhotos(mapOf(beach.id to listOf(Photo("p", beach.id))), art)

@Composable
private fun Choosing(ticks: Ticks) = NestBabyTheme {
    FullScreen { PrintScreen(memories, photos, ticks, PrintActions({}, {}, {}, {}, onStudio = {})) }
}

/** Design: tick some memories, and the button says how many print. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun PrintChooseScreenshot() = Choosing(Ticks(PrintChoice.PICKED, setOf(beach.id, cake.id)))

/** Design: nothing is ticked at first, so there is nothing to print yet. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun PrintNothingChosenScreenshot() = Choosing(Ticks(PrintChoice.PICKED, emptySet()))

/** The phone's largest font size. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun PrintLargestFontScreenshot() = Choosing(Ticks(PrintChoice.ALL, memories.map { it.id }.toSet()))

/** Design: a photo that is not on the phone is said before printing. */
@PreviewTest
@Preview(showBackground = true, widthDp = 390, heightDp = 300)
@Composable
fun PrintMissingPhotosScreenshot() = NestBabyTheme { MissingPhotosDialog(2) {} }

/** Design: Print is at the top of the Memories tab. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 100)
@Composable
fun MemoriesHeaderWithPrintScreenshot() =
    NestBabyTheme {
        val now = LocalDateTime.of(2026, 12, 18, 9, 0)
        Header(Tab.MEMORIES, Shown(now, sampleLogbook(now), memories = memories), onPrint = {}) {}
    }

/** A slow connection: the parent sees what is going on, and can stop it. */
@PreviewTest
@Preview(showBackground = true, widthDp = 390, heightDp = 300)
@Composable
fun PrintGettingPhotosScreenshot() = NestBabyTheme { GettingPhotosDialog {} }

@Composable
private fun Studio(
    state: StudioState,
    choice: StudioChoice = StudioChoice(57),
) = NestBabyTheme { FullScreen { StudioScreen(state, choice, StudioActions()) } }

/** Design (2026-12-25-print-studio-design.md): the files a studio takes, in its page sizes. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun StudioChooseScreenshot() = Studio(StudioState.Ready())

/** Design: pictures for a photo lab; a place that could not be written is said. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun StudioPicturesFailedScreenshot() =
    Studio(StudioState.Ready(StudioProblem.NOT_SAVED), StudioChoice(1, StudioKind.PICTURES, StudioSize.CARD))

/** The phone's largest font size. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun StudioLargestFontScreenshot() = Studio(StudioState.Ready())

private fun typed(
    across: String,
    down: String,
) = TypedSize(across, down).let { StudioChoice(57, size = it.size, typed = it) }

/** Design: any other size is typed; a poster says how sharp it is. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun StudioOtherSizeScreenshot() = Studio(StudioState.Ready(), typed("60", "90"))

/** Design: a side no page can have is marked, and there is nothing to save yet; at the phone's largest font size. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 1200, fontScale = 2f)
@Composable
fun StudioOtherSizeWrongScreenshot() = Studio(StudioState.Ready(), typed("20", "300"))

/** Design: an album takes a while, so the page being made shows, with a way to stop. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 500)
@Composable
fun StudioMakingScreenshot() = Studio(StudioState.Making(12, 57))

/** Design: what was saved. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 500)
@Composable
fun StudioDoneScreenshot() = Studio(StudioState.Done(57))
