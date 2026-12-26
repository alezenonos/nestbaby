package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.Canvas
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
import com.alezenonos.nestbaby.logbook.GrowthMeasure
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.printing.FeedKind
import com.alezenonos.nestbaby.printing.FirstYear
import com.alezenonos.nestbaby.printing.Grown
import com.alezenonos.nestbaby.printing.PageSize
import com.alezenonos.nestbaby.printing.PrintChoice
import com.alezenonos.nestbaby.printing.PrintKind
import com.alezenonos.nestbaby.printing.StudioSize
import com.alezenonos.nestbaby.printing.YearAbout
import com.alezenonos.nestbaby.printing.YearTotal
import com.alezenonos.nestbaby.printing.pageSize
import com.alezenonos.nestbaby.printing.paperOf
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.PhotoArt
import com.alezenonos.nestbaby.ui.ShownPhotos
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate

// Made up: no family's numbers.
private val breastfeeds = listOf(290, 230, 190, 170, 140, 110, 80, 50, 20, 3, 0, 0)
private val bottles = listOf(40, 70, 80, 90, 95, 100, 110, 120, 130, 125, 110, 90)
private val meals = listOf(0, 0, 0, 0, 0, 2, 20, 35, 45, 55, 60, 70)

internal val fullYear =
    FirstYear(
        born = LocalDate.of(2025, 12, 14),
        growth =
            listOf(
                Grown(GrowthMeasure.WEIGHT, "3.2 kg", "10.46 kg", "At birth to 28 November 2026"),
                Grown(GrowthMeasure.LENGTH, "49.5 cm", "75.0 cm", "20 December 2025 to 28 November 2026"),
                Grown(GrowthMeasure.HEAD, null, "45.5 cm", "28 November 2026"),
            ),
        totals =
            listOf(
                YearTotal("2,730", "feeds", YearAbout.FEEDS),
                YearTotal("1,904", "nappies", YearAbout.NAPPIES),
                YearTotal("171", "litres of milk from bottles", YearAbout.FEEDS),
                YearTotal("512", "hours of breastfeeding", YearAbout.FEEDS),
                YearTotal("401", "feeds between midnight and 6", YearAbout.NIGHTS),
                YearTotal("Over 30", "foods tasted", YearAbout.FOODS),
            ),
        months =
            List(12) { month ->
                listOf(FeedKind.BREASTFEEDS to breastfeeds, FeedKind.BOTTLES to bottles, FeedKind.MEALS to meals)
                    .filter { it.second[month] > 0 }
                    .associate { (kind, counts) -> kind to counts[month] }
            },
        counted = "Counted from what Alex and Sam logged. Feeds were logged on 350 of the 365 days.",
    )

/** A family that logged a few nappies and one weight. */
private val sparse =
    fullYear.copy(
        growth = fullYear.growth.take(1),
        totals = listOf(YearTotal("12", "nappies", YearAbout.NAPPIES)),
        months = List(12) { emptyMap() },
        counted = "Counted from what Sam logged and what was brought in from another app.",
    )

/** One that began late, with bottles only, and no photo. */
private val late =
    fullYear.copy(
        totals = fullYear.totals.take(2) + fullYear.totals.takeLast(2),
        months = List(12) { if (it < 9) emptyMap() else mapOf(FeedKind.BOTTLES to 4 + it) },
    )

internal fun yearPage(
    year: FirstYear,
    picture: Bitmap?,
    name: String = "Mia",
    paper: Pair<Int, Int> = A4,
): Bitmap {
    val full = pageSize(paper.first, paper.second)
    val size = PageSize(full.width / 2, full.height / 2)
    val photo = picture?.let { PrintedPhoto(Photo("p", "m"), PhotoSize.FULL, it.width.toFloat() / it.height) }
    val page = FirstYearPage(year, name, photo, paperOf(size, 0f))
    return createBitmap(size.width, size.height).also {
        page.drawPhotos(Canvas(it), listOfNotNull(picture))
        page.drawWords(Canvas(it), alone = false)
    }
}

@Composable
private fun Pages(vararg pages: Bitmap) =
    Row(Modifier.background(Color.LightGray).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        pages.forEach {
            val sheet = Modifier.width(560.dp).border(1.dp, Color.Gray)
            Image(it.asImageBitmap(), contentDescription = null, sheet, contentScale = ContentScale.FillWidth)
        }
    }

/** Design (2026-12-25-first-year-page-design.md): a year with everything logged, with a tall photo and a wide one. */
@PreviewTest
@Preview(widthDp = 1156, heightDp = 820)
@Composable
fun FirstYearFullScreenshot() = Pages(yearPage(fullYear, picture(900, 1200)), yearPage(fullYear, picture(1200, 900)))

/** Design: what nobody logged is left out, and the rest closes up; a long name still fits. */
@PreviewTest
@Preview(widthDp = 1156, heightDp = 820)
@Composable
fun FirstYearSparseScreenshot() =
    Pages(yearPage(sparse, picture(1200, 1200)), yearPage(late, null, name = "Αλεξάνδρα-Κωνσταντίνα"))

/** Design: on other paper the same page is made to fit, in the middle. */
@PreviewTest
@Preview(widthDp = 1156, heightDp = 860)
@Composable
fun FirstYearOtherPaperScreenshot() =
    Pages(
        yearPage(fullYear, picture(900, 1200), paper = CARD),
        yearPage(fullYear, picture(900, 1200), paper = A4.second to A4.first),
    )

private val sky = Brush.verticalGradient(listOf(Color(0xFF8EC5E8), Color(0xFFF2DFB3)))
private val art = PhotoArt({ _, _, modifier -> Box(modifier.background(sky)) }, { _, _ -> }, { _, _ -> }, { _, _ -> })
private val choices =
    listOf("First birthday", "The beach", "First steps", "Bath time").map {
        PagePhoto(Memory(it, LocalDate.of(2026, 12, 14), YOU, id = it), Photo(it, it))
    }

@Composable
private fun Choosing(
    picked: PagePhoto?,
    dark: Boolean = false,
) = NestBabyTheme(dark) {
        val page = drawnPage(fullYear, "Mia", picked?.photo, picked?.let { picture(900, 1200) })
        val pick = PhotoPick(choices, picked, ShownPhotos(emptyMap(), art))
        FullScreen {
            FirstYearScreen(FirstYearShown("Mia's first year", fullYear, page), pick, FirstYearActions(onStudio = {}))
        }
    }

/** Design: the page as it will print, the photos to pick from, and the two ways to print it. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun FirstYearScreenScreenshot() = Choosing(choices.first())

/** Design, Dark screen: the page itself stays white, as the paper is. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFF14120F, widthDp = 390, heightDp = 844)
@Composable
fun DarkFirstYearScreenshot() = Choosing(choices.first(), dark = true)

/** The phone's largest font size, and no photo. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun FirstYearLargestFontScreenshot() = Choosing(null)

/** Design: Print memories starts with the first year, once it is over. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun PrintWithFirstYearScreenshot() = NestBabyTheme { FullScreen { YearFirst() } }

/** Design, Dark screen: the row for the first year is a card like the others. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFF14120F, widthDp = 390, heightDp = 844)
@Composable
fun DarkPrintWithFirstYearScreenshot() = NestBabyTheme(dark = true) { FullScreen { YearFirst() } }

/** The phone's largest font size. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun PrintWithFirstYearLargestFontScreenshot() = NestBabyTheme { FullScreen { YearFirst() } }

@Composable
private fun YearFirst() {
    val actions = PrintActions({}, {}, {}, {}, onStudio = {}, firstYear = YearRow("Mia's first year") {})
    PrintScreen(choices.map { it.memory }, null, Ticks(PrintChoice.PICKED, emptySet()), actions)
}

/** Design: a studio gets the page in any of its sizes, with a word when the smallest type gets hard to read. */
@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun FirstYearStudioScreenshot() =
    NestBabyTheme {
        val choice = StudioChoice(1, size = StudioSize.CARD, what = PrintKind.FIRST_YEAR)
        FullScreen { StudioScreen(StudioState.Ready(), choice, StudioActions()) }
    }

/** Design: the same page on a square, a card and a poster, on its side too, whatever the paper's shape. */
@PreviewTest
@Preview(widthDp = 1156, heightDp = 640)
@Composable
fun FirstYearStudioSizesScreenshot() =
    Row(Modifier.background(Color.LightGray).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("20" to "20", "10" to "15", "60" to "90", "30" to "20").forEach { (across, down) ->
            val size = checkNotNull(StudioSize.other(across, down))
            val page = yearPage(fullYear, picture(900, 1200), paper = size.width to size.height)
            val sheet = Modifier.width(274.dp).border(1.dp, Color.Gray)
            Image(page.asImageBitmap(), contentDescription = null, sheet, contentScale = ContentScale.FillWidth)
        }
    }
