package com.alezenonos.nestbaby.ui.importing

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.importing.ImportBatch
import com.alezenonos.nestbaby.importing.ImportState
import com.alezenonos.nestbaby.photos.SavedMatch
import com.alezenonos.nestbaby.photos.SavedPhoto
import com.alezenonos.nestbaby.photos.SavedPhotosState
import com.alezenonos.nestbaby.photos.SavedPhotosStep
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.ZoneId

private val found =
    SavedMatch(
        toAdd = List(11) { SavedPhoto("m$it", "$it.jpg", "") },
        missing = listOf("First smile", "First bath"),
        alreadyHere = 3,
        noRoom = 0,
    )

@Composable
private fun Screen(step: SavedPhotosStep) =
    NestBabyTheme { SavedPhotosScreen(SavedPhotosState(step), SavedPhotosActions()) }

/** The import screen once the memories name photos that are not here. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SavedPhotosOfferScreenshot() =
    NestBabyTheme {
        val import = ImportBatch("i1", "f", "u", "2026-12-20T10:00:00Z", records = 566)
        val actions = ImportActions(photos = PhotosOffer(waiting = 13))
        ImportScreen(ImportState(), listOf(import), "Mia", actions, ZoneId.of("Asia/Nicosia"))
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SavedPhotosFoundScreenshot() = Screen(SavedPhotosStep.Found(found))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SavedPhotosNothingNewScreenshot() =
    Screen(SavedPhotosStep.Found(SavedMatch(emptyList(), emptyList(), alreadyHere = 14, noRoom = 0)))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SavedPhotosAddingScreenshot() = Screen(SavedPhotosStep.Adding(now = 4, of = 11))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SavedPhotosDoneScreenshot() = Screen(SavedPhotosStep.Done(added = 10, failed = 1))
