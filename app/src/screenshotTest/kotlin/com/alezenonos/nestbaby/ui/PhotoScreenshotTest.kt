package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoDraft
import com.alezenonos.nestbaby.photos.PhotoSize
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
    )
private const val TALL = 3f / 4f
private val sky = Brush.verticalGradient(listOf(Color(0xFF8EC5E8), Color(0xFFF2DFB3)))
private val dusk = Brush.verticalGradient(listOf(Color(0xFF6D5BA8), Color(0xFFF0A37A)))

private fun photosOf(
    memory: Memory,
    count: Int,
) = List(count) { Photo("${memory.id}$it", memory.id) }

/**
 * Design: the whole first photo across the top of the card, "Waiting to upload", and a plain placeholder. The last
 * memory came from another app, which its card does not mention.
 */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1250)
@Composable
fun MemoriesWithPhotosScreenshot() =
    NestBabyTheme {
        val saved =
            mapOf(
                beach.id to listOf(Photo("p1", beach.id, waiting = true)),
                smile.id to listOf(Photo("p2", smile.id, here = false)),
            )
        MemoriesScreen(listOf(beach, smile, steps), ShownPhotos(saved, art), {}, {})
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
        MemoryFormScreen(beach, today, {}, photos = {
            PhotoFields(photosOf(beach, 1), PhotoDraft(picked = listOf("a")), art, {}) {}
        }) {}
    }

/** Design: three photos are all a memory can have. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun MemoryFormFullOfPhotosScreenshot() =
    NestBabyTheme {
        MemoryFormScreen(beach, today, {}, photos = { PhotoFields(photosOf(beach, 3), PhotoDraft(), art, {}) {} }) {}
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun MemoryWithPhotosScreenshot() =
    NestBabyTheme {
        MemoryScreen(beach, {}, EntryChange({}, {}), photos = { PhotoColumn(photosOf(beach, 3), art) {} })
    }

/** Design, Passing through: a photo that is no longer here says how it can come back. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1150)
@Composable
fun MemoryWithPhotoGoneScreenshot() =
    NestBabyTheme {
        val photos = photosOf(beach, 1) + Photo("p2", beach.id, here = false, gone = true)
        MemoryScreen(beach, {}, EntryChange({}, {}), photos = { PhotoColumn(photos, art) {} })
    }

@PreviewTest
@Preview(widthDp = 390, heightDp = 844)
@Composable
fun PhotoFullScreenScreenshot() = NestBabyTheme { PhotoViewer(photosOf(beach, 3), 1, art) {} }
