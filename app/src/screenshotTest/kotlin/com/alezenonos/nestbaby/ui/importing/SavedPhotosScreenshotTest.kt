package com.alezenonos.nestbaby.ui.importing

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.importing.A_PHOTO
import com.alezenonos.nestbaby.importing.ImportBatch
import com.alezenonos.nestbaby.importing.ImportState
import com.alezenonos.nestbaby.importing.ImportStep
import com.alezenonos.nestbaby.importing.ImportSummary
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

@Composable
private fun Offer(
    missing: List<String>,
    state: ImportState = ImportState(),
) = NestBabyTheme {
    val import = ImportBatch("i1", "f", "u", "2026-12-20T10:00:00Z", records = 566)
    val actions = ImportActions(photos = PhotosOffer(missing))
    ImportScreen(state, listOf(import), "Mia", actions, ZoneId.of("Asia/Nicosia"))
}

/** The import screen once the memories name photos that are not here: many of them. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1100)
@Composable
fun SavedPhotosOfferScreenshot() =
    Offer(listOf("First smile", "First bath", "First walk", "At the beach", "First word") + List(8) { "Day ${it + 1}" })

/** Two are missing, and the parent has just picked a photo as the file. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun PhotoPickedAsFileScreenshot() =
    Offer(listOf("First smile", "First bath"), ImportState(message = A_PHOTO))

/** A saved copy's records are here, on a phone that still misses the photos. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SavedCopyPhotosNextScreenshot() =
    Offer(
        listOf("First smile", "First bath"),
        ImportState(ImportStep.Done(added = 566, broughtBack = 0, savedCopy = true)),
    )

/** A new phone: the records came back by themselves, only the photos are missing. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SavedCopyOnlyPhotosScreenshot() =
    Offer(
        listOf("First smile", "First bath"),
        ImportState(ImportStep.Summary(ImportSummary("Mia", emptyList(), 566, 0, emptyList(), 2, 0, savedCopy = true))),
    )

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SavedPhotosLookingScreenshot() = Screen(SavedPhotosStep.Looking)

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
