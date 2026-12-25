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
 * The photos the memories miss, to add from a folder: [missing] has the memory's title for each, and [message] says
 * why the last folder did not work.
 */
internal class PhotosOffer(
    val missing: List<String>,
    val message: String? = null,
    val onChoose: () -> Unit = {},
)

@Composable
internal fun SavedPhotosOffer(offer: PhotosOffer) {
    val waiting = offer.missing.size
    if (waiting == 0) return
    var all by rememberSaveable { mutableStateOf(false) }
    SectionLabel("Saved photos")
    offer.message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
    val lead = if (waiting == 1) "1 photo is" else "$waiting photos are"
    Text(
        "$lead missing from your memories on this phone. Choose a folder that has them: the photos folder of a saved " +
            "copy, once you unzip the file, or one where you saved all the photos from your other app.",
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
    OutlinedButton(onClick = offer.onChoose) { Text("Choose the photo folder", fontSize = 16.sp) }
    Titles("Memories missing a photo", if (all) offer.missing else offer.missing.take(TITLES_SHOWN))
    if (!all && waiting > TITLES_SHOWN) TextButton(onClick = { all = true }) { Text("Show all $waiting") }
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
    val onChoose: () -> Unit = {},
    val onAdd: () -> Unit = {},
)

/** What a chosen folder has for the memories, and adding it, at [state]'s step. */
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
                    SaveButton("Choose another folder", onClick = actions.onChoose)
                } else {
                    SaveButton("Add ${photosText(count)}", onClick = actions.onAdd)
                }
            }
            is SavedPhotosStep.Done -> SaveButton("Done", onClick = actions.onBack)
            else -> Unit
        }
    }
    FormScreen("Add saved photos", actions.onBack, bottom = bottom) {
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
        when (step) {
            is SavedPhotosStep.Found -> Found(step.match)
            is SavedPhotosStep.Adding -> {
                Working("Adding photo ${step.now} of ${step.of}…")
                Quiet("Keep the app open until this is done.")
            }
            is SavedPhotosStep.Done -> Added(step)
            SavedPhotosStep.Looking, SavedPhotosStep.Idle -> Working("Looking in the folder…")
        }
    }
}

@Composable
private fun Found(match: SavedMatch) {
    val found = match.toAdd.size
    Title(if (found == 0) "Nothing new in this folder" else "${photosText(found)} found")
    if (found > 0) Quiet("Each goes to the memory it belongs to. The place it was taken is left out.")
    if (match.alreadyHere > 0) Quiet("${photosText(match.alreadyHere)} already here.")
    if (match.noRoom > 0) Quiet(noRoomText(match.noRoom))
    if (match.missing.isEmpty()) return
    Titles("Not in this folder", match.missing)
    Quiet("These memories name a photo the folder doesn't have. You can add them later.")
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
