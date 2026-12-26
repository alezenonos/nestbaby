package com.alezenonos.nestbaby.ui.importing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.photos.PHOTO_LIMIT
import com.alezenonos.nestbaby.photos.SavedMatch
import com.alezenonos.nestbaby.photos.SavedPhotosState
import com.alezenonos.nestbaby.photos.SavedPhotosStep
import com.alezenonos.nestbaby.photos.addedText
import com.alezenonos.nestbaby.photos.photosText
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.SectionLabel

// Before the first folder every photo is missing, so a long list opens only when asked.
private const val TITLES_SHOWN = 5

/**
 * The photos the memories miss: [missing] has the memory's title for each, and [message] says why the last try did
 * not work. They come from a saved copy ([onCopy]), a folder ([onFolder]), or the saved copy whose records were just
 * brought in ([onSameFile], null once it was searched).
 */
internal class PhotosOffer(
    val missing: List<String>,
    val message: String? = null,
    val onCopy: () -> Unit = {},
    val onFolder: () -> Unit = {},
    val onSameFile: (() -> Unit)? = {},
)

@Composable
internal fun SavedPhotosOffer(offer: PhotosOffer) {
    if (offer.missing.isEmpty()) return
    SectionLabel("Saved photos")
    Problem(offer.message)
    Text(
        "${missingText(offer)} Bring them back from a copy saved from this app: the whole .zip file. If you " +
            "saved them from another app, choose the folder they are in.",
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
    OutlinedButton(onClick = offer.onCopy) { Text("Choose the saved copy", fontSize = 16.sp) }
    OutlinedButton(onClick = offer.onFolder) { Text("Choose the photo folder", fontSize = 16.sp) }
    MissingTitles(offer.missing)
}

/** The offer after a saved copy's records are here: its photos come from the same file. */
@Composable
internal fun SamePhotos(offer: PhotosOffer) {
    SectionLabel("Saved photos")
    Problem(offer.message)
    Text("${missingText(offer)} This copy may have them.", fontSize = 15.sp, lineHeight = 22.sp)
    MissingTitles(offer.missing)
}

private fun missingText(offer: PhotosOffer): String {
    val count = offer.missing.size
    return "${photosText(count)} ${if (count == 1) "is" else "are"} missing from your memories on this phone."
}

@Composable
private fun Problem(message: String?) {
    message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
}

@Composable
private fun MissingTitles(titles: List<String>) {
    var all by rememberSaveable { mutableStateOf(false) }
    Titles("Memories missing a photo", if (all) titles else titles.take(TITLES_SHOWN))
    if (!all && titles.size > TITLES_SHOWN) TextButton(onClick = { all = true }) { Text("Show all ${titles.size}") }
}

/** A card of memory titles. */
@Composable
private fun Titles(
    label: String,
    titles: List<String>,
) {
    SectionLabel(label)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            titles.forEach { Text(it, fontSize = 15.sp, lineHeight = 24.sp) }
        }
    }
}

/** What the saved photos screen's buttons do. */
internal class SavedPhotosActions(
    val onBack: () -> Unit = {},
    val onAdd: () -> Unit = {},
)

/** What a chosen folder or saved copy has for the memories, and adding it, at [state]'s step. */
@Composable
internal fun SavedPhotosScreen(
    state: SavedPhotosState,
    actions: SavedPhotosActions,
) {
    val step = state.step
    val bottom: @Composable () -> Unit = {
        when (step) {
            is SavedPhotosStep.Found -> {
                val count = step.match.toAdd.size
                if (count == 0) {
                    SaveButton("Back", onClick = actions.onBack)
                } else {
                    SaveButton("Add ${photosText(count)}", onClick = actions.onAdd)
                }
            }
            is SavedPhotosStep.Done -> SaveButton("Done", onClick = actions.onBack)
            else -> Unit
        }
    }
    FormScreen("Add saved photos", actions.onBack, bottom = bottom) {
        Problem(state.message)
        when (step) {
            is SavedPhotosStep.Found -> Found(step.match)
            is SavedPhotosStep.Adding -> {
                Working("Adding photo ${step.now} of ${step.of}…")
                Quiet("Keep the app open until this is done.")
            }
            is SavedPhotosStep.Done -> Added(step)
            SavedPhotosStep.Looking, SavedPhotosStep.Idle -> {
                Working("Looking for your photos…")
                Quiet("A saved copy that is in the cloud is downloaded first, which can take a few minutes.")
            }
        }
    }
}

@Composable
private fun Found(match: SavedMatch) {
    val found = match.toAdd.size
    Title(if (found == 0) "No new photos there" else "${photosText(found)} found")
    if (found > 0) Quiet("Each goes to the memory it belongs to. The place it was taken is left out.")
    if (match.alreadyHere > 0) Quiet("${photosText(match.alreadyHere)} already here.")
    if (match.noRoom > 0) Quiet(noRoomText(match.noRoom))
    if (match.missing.isEmpty()) return
    Titles("Not found there", match.missing)
    Quiet("These memories still miss a photo. You can add it later.")
}

private fun noRoomText(count: Int) = "${photosText(count)} left out: a memory holds up to $PHOTO_LIMIT."

@Composable
private fun Added(done: SavedPhotosStep.Done) {
    Title(addedText(done))
    if (done.failed > 0) Quiet("${photosText(done.failed)} left out: the file couldn't be read as a picture.")
    if (done.noRoom > 0) Quiet(noRoomText(done.noRoom))
    if (done.added == 0) return
    Text(
        "You can see them in Memories now. New ones are sent to the other parent's phone while the app is open and " +
            "online, which can take a while.",
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
}

@Composable
private fun Title(text: String) {
    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
}
