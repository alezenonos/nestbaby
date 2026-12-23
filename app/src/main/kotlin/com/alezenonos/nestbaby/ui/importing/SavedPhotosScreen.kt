package com.alezenonos.nestbaby.ui.importing

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.photos.SavedFile
import com.alezenonos.nestbaby.photos.SavedMatch
import com.alezenonos.nestbaby.photos.SavedPhotosState
import com.alezenonos.nestbaby.photos.SavedPhotosStep
import com.alezenonos.nestbaby.photos.addedText
import com.alezenonos.nestbaby.photos.photosText
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.SectionLabel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** The files in the folder at [tree], as the phone's folder picker gave it; not those in folders inside it. */
internal suspend fun ContentResolver.filesIn(
    tree: Uri,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
): List<SavedFile> =
    withContext(dispatcher) {
        val folder = DocumentsContract.getTreeDocumentId(tree)
        val columns =
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder)
        val cursor = query(children, columns, null, null, null) ?: throw IOException("No folder at the picked place")
        cursor.use {
            buildList {
                while (it.moveToNext()) {
                    val address = DocumentsContract.buildDocumentUriUsingTree(tree, it.getString(0))
                    if (!it.isNull(1)) add(SavedFile(it.getString(1), address.toString()))
                }
            }
        }
    }

/** The [waiting] photos the memories name, to add from a folder; [message] says why the last folder did not work. */
internal class PhotosOffer(
    val waiting: Int,
    val message: String? = null,
    val onChoose: () -> Unit = {},
)

@Composable
internal fun SavedPhotosOffer(offer: PhotosOffer) {
    val waiting = offer.waiting
    if (waiting == 0) return
    SectionLabel("Saved photos")
    offer.message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
    val lead = if (waiting == 1) "1 photo is" else "$waiting photos are"
    Text(
        "$lead named in your memories but not here yet. In your other app, save them all into one folder on this " +
            "phone. Then choose the folder here.",
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
    OutlinedButton(onClick = offer.onChoose) { Text("Choose the photo folder", fontSize = 16.sp) }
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
    if (match.noRoom > 0) Quiet("${photosText(match.noRoom)} left out: a memory holds up to five.")
    if (match.missing.isEmpty()) return
    SectionLabel("Not in this folder")
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            match.missing.forEach { Text(it, fontSize = 15.sp, lineHeight = 24.sp) }
        }
    }
    Quiet("These memories name a photo the folder doesn't have. You can add them later.")
}

@Composable
private fun Added(done: SavedPhotosStep.Done) {
    Title(addedText(done))
    if (done.failed > 0) Quiet("${photosText(done.failed)} left out: the file couldn't be read as a picture.")
    if (done.added == 0) return
    Text(
        "You can see them in Memories now. They are sent to the other parent's phone while the app is open and " +
            "online, which can take a while.",
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
}

@Composable
private fun Title(text: String) {
    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
}
