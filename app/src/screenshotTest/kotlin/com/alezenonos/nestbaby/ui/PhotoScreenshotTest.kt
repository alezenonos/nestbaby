package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.alezenonos.nestbaby.logbook.ANOTHER_APP
import com.alezenonos.nestbaby.logbook.Easter
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.FestiveChoice
import com.alezenonos.nestbaby.logbook.FestiveSwitches
import com.alezenonos.nestbaby.logbook.FestiveTips
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.album
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoDraft
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.ui.exporting.CopyReminder
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate

private val today = LocalDate.of(2026, 12, 18)
private val beach = Memory("First time at the beach", today.minusDays(3), "Sam", "Sand everywhere.", id = "beach")
private val smile = Memory("First smile", today.minusDays(9), YOU, "At Sam, during bath time.", id = "smile")
private val steps = Memory("First steps", today.minusDays(12), ANOTHER_APP, id = "steps")

/** Plain colours in place of pictures; a photo that is not on the phone yet is the app's own placeholder. */
private val art =
    PhotoArt(
        saved = { photo, size, modifier ->
            when {
                !photo.here -> PhotoPlaceholder(modifier)
                size == PhotoSize.FULL ->
                    Box(modifier, contentAlignment = Alignment.Center) {
                        Box(modifier.fillMaxWidth().aspectRatio(PHOTO_SHAPE).background(sky))
                    }
                else -> Box(modifier.background(sky))
            }
        },
        whole = { photo, modifier ->
            if (photo.here) {
                Box(modifier.aspectRatio(TALL).background(sky))
            } else {
                PhotoPlaceholder(modifier.aspectRatio(PHOTO_SHAPE))
            }
        },
        picked = { _, modifier -> Box(modifier.background(dusk)) },
        pickedWhole = { _, modifier -> WholePicture(dotted(450, 1200), modifier) },
    )
private const val TALL = 3f / 4f
private val sky = Brush.verticalGradient(listOf(Color(0xFF8EC5E8), Color(0xFFF2DFB3)))
private val dusk = Brush.verticalGradient(listOf(Color(0xFF6D5BA8), Color(0xFFF0A37A)))

private fun photosOf(
    memory: Memory,
    count: Int,
) = List(count) { Photo("${memory.id}$it", memory.id) }

private val born = LocalDate.of(2025, 12, 14)
private val help = MemoryHelp(today, FestiveTips(born, "CY"))
private val actions = MemoryActions({}, EntryChange({}, {}))

/** The album of [memories], with the photos [saved]. */
@Composable
private fun Album(
    memories: List<Memory>,
    saved: Map<String, List<Photo>>,
    name: String = "Mia",
    reminder: CopyReminder? = null,
) {
    val page = ShownAlbum(memories.album(name, born, today), born, reminder)
    MemoriesScreen(page, ShownPhotos(saved, art), rememberAlbumPlace()) {}
}

/**
 * Design, Album: two columns, each photo whole, "Waiting to upload", a plain placeholder, and a coloured tile for a
 * memory without a photo.
 */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoriesWithPhotosScreenshot() =
    NestBabyTheme {
        val saved =
            mapOf(
                beach.id to listOf(Photo("p1", beach.id, waiting = true)),
                smile.id to listOf(Photo("p2", smile.id, here = false)),
            )
        Album(listOf(beach, smile, steps), saved)
    }

/** Save a copy design, "The reminder": it stands above the memories, never over them. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoriesCopyReminderScreenshot() =
    NestBabyTheme {
        val saved = mapOf(beach.id to photosOf(beach, 1), smile.id to photosOf(smile, 1))
        Album(listOf(beach, smile, steps), saved, reminder = CopyReminder(12, shared = true, {}, {}))
    }

/** A picture of one [width] and [height], with a dark dot in the middle of its top and bottom edges. */
private fun dotted(
    width: Int,
    height: Int,
) = ImageBitmap(width, height).also { image ->
    val canvas = Canvas(image)
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color(0xFF8EC5E8) })
    listOf(DOT, height - DOT).forEach { y ->
        canvas.drawCircle(Offset(width / 2f, y), DOT, Paint().apply { color = Color(0xFF1E2430) })
    }
}

private const val DOT = 24f

/** Design, Memories that feel special: a tall and a wide photo each show whole, both dots of each in view. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 900)
@Composable
fun WholePicturesScreenshot() =
    NestBabyTheme {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WholePicture(dotted(300, 400), Modifier)
            WholePicture(dotted(400, 300), Modifier)
        }
    }

/** Design: the main photo large, each photo with a way to take it off, and a button for another. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun MemoryFormPhotosScreenshot() =
    NestBabyTheme {
        MemoryFormScreen(beach, help, {}, photos = {
            PhotoFields(photosOf(beach, 1), PhotoDraft(picked = listOf("a")), art, {}) {}
        }) {}
    }

/** Issue 151: a tall photo just picked shows whole, both dots in view, and two photos are "Photos". */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1400)
@Composable
fun PhotoFieldsTallPickedScreenshot() =
    NestBabyTheme { PhotoFields(emptyList(), PhotoDraft(picked = listOf("a", "b")), art, {}) {} }

/** Design: three photos are all a memory can have. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun MemoryFormFullOfPhotosScreenshot() =
    NestBabyTheme {
        MemoryFormScreen(beach, help, {}, photos = { PhotoFields(photosOf(beach, 3), PhotoDraft(), art, {}) {} }) {}
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun MemoryWithPhotosScreenshot() =
    NestBabyTheme {
        MemoryScreen(beach, MemoryAround(born, smile), actions, photos = { PhotoColumn(photosOf(beach, 3), art) {} })
    }

/** Design, Passing through: a photo that is no longer here says how it can come back. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1150)
@Composable
fun MemoryWithPhotoGoneScreenshot() =
    NestBabyTheme {
        val photos = photosOf(beach, 1) + Photo("p2", beach.id, here = false, gone = true)
        MemoryScreen(beach, MemoryAround(born, smile), actions, photos = { PhotoColumn(photos, art) {} })
    }

@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun PhotoFullScreenScreenshot() = NestBabyTheme { PhotoViewer(photosOf(beach, 3), 1, art) {} }

private val festive =
    listOf(
        Memory("First birthday", LocalDate.of(2026, 12, 14), YOU, id = "birthday", festive = Festive.BIRTHDAY),
        Memory("The tree is up", LocalDate.of(2026, 12, 6), "Sam", "Hello, lights.", id = "tree", festive = Festive.CHRISTMAS),
        Memory("First word", LocalDate.of(2026, 12, 2), YOU, "\"Mama\", twice, to the cat.", id = "word"),
        Memory("Waves", LocalDate.of(2026, 7, 11), YOU, "She laughed at each one.", id = "waves", festive = Festive.SUMMER),
        Memory("Red eggs", LocalDate.of(2026, 4, 12), "Sam", id = "eggs", festive = Festive.EASTER),
        Memory("Came home", LocalDate.of(2025, 12, 17), YOU, "Three days old.", id = "home"),
    )

/** Design, Festive touches: decorated memories stand out a little beside plain ones, month by month. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1400)
@Composable
fun FestiveAlbumScreenshot() =
    NestBabyTheme {
        Album(festive, (festive.take(2) + festive[4]).associate { it.id to photosOf(it, 1) })
    }

/** The phone's largest font size: nothing in the album is cut off. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1400, fontScale = 2f)
@Composable
fun AlbumLargestFontScreenshot() = NestBabyTheme { Album(festive.take(3), emptyMap(), "Wilhelmina Bartholomew") }

/** Design: the decoration sits above the photo, never on it. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun FestiveMemoryScreenshot() =
    NestBabyTheme {
        val around = MemoryAround(born, festive[2])
        MemoryScreen(festive[1], around, actions, photos = { PhotoColumn(photosOf(festive[1], 1), art) {} })
    }

/** The four decorations, as wide as a phone. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 260)
@Composable
fun FestiveBandsScreenshot() =
    NestBabyTheme {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Festive.entries.forEach { FestiveBand(it, Modifier.fillMaxWidth().height(46.dp)) }
        }
    }

/** Design: None is chosen first, and the date's own touch is one tap away. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoryFormSuggestionScreenshot() =
    NestBabyTheme { MemoryFormScreen(Memory("The tree is up", LocalDate.of(2026, 12, 6), YOU), help, {}) {} }

/** A touch already chosen stays chosen, beside the one its date suggests. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoryFormChosenTouchScreenshot() =
    NestBabyTheme { MemoryFormScreen(festive[1].copy(festive = Festive.SUMMER), help, {}) {} }

private val noSwitches =
    object : FestiveSwitches {
        override fun turn(
            touch: Festive,
            on: Boolean,
        ) = Unit

        override fun keep(easter: Easter?) = Unit
    }

/** Design: each touch can be turned off, and the family says which Easter it keeps. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 400)
@Composable
fun FestiveSettingsScreenshot() =
    NestBabyTheme {
        Column { FestiveRows(FestiveChoice(setOf(Festive.SUMMER), Easter.ORTHODOX), noSwitches) }
    }
