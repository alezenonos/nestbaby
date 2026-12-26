package com.alezenonos.nestbaby.ui.exporting

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.exporting.CopiedBaby
import com.alezenonos.nestbaby.exporting.CopyFlow
import com.alezenonos.nestbaby.exporting.CopyPlace
import com.alezenonos.nestbaby.exporting.CopySize
import com.alezenonos.nestbaby.exporting.CopyState
import com.alezenonos.nestbaby.exporting.SavedAt
import com.alezenonos.nestbaby.exporting.copyFileName
import com.alezenonos.nestbaby.exporting.savedAt
import com.alezenonos.nestbaby.exporting.sizeText
import com.alezenonos.nestbaby.importing.recordsText
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.photos.photosText
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.importing.Quiet
import com.alezenonos.nestbaby.ui.importing.Working
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate

/** Saving a copy of [baby]'s log over [flow], to a place picked on the phone's own save screen. */
@Composable
internal fun CopyHost(
    flow: CopyFlow,
    baby: CopiedBaby,
    onBack: () -> Unit,
) {
    val state by flow.state.collectAsState()
    val resolver = LocalContext.current.contentResolver
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            uri?.let { flow.save(baby, PickedFile(resolver, it)) }
        }
    val back = {
        flow.leave()
        onBack()
    }
    BackHandler(onBack = back)
    val size by flow.size.collectAsState(CopySize())
    CopyScreen(state, baby.name, size, back) { picker.launch(copyFileName(LocalDate.now())) }
}

/** The file at [uri] that the phone's save screen gave. */
internal class PickedFile(
    private val resolver: ContentResolver,
    private val uri: Uri,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CopyPlace {
    override val at = savedAt(uri.authority)

    override suspend fun isNew(): Boolean =
        withContext(io) {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
                it.moveToFirst() && !it.isNull(0) && it.getLong(0) == 0L
            } == true
        }

    // "wt" empties a file that is being replaced; plain "w" may leave its old end in place.
    override suspend fun write(content: suspend (OutputStream) -> Unit) =
        withContext(io) {
            val output = resolver.openOutputStream(uri, "wt") ?: throw IOException("No file at the picked place")
            output.use { content(it) }
        }

    override suspend fun delete() {
        withContext(io) { DocumentsContract.deleteDocument(resolver, uri) }
    }
}

/** The screen that saves a copy of [baby]'s log, at [state]; the copy would be of this [size]. */
@Composable
internal fun CopyScreen(
    state: CopyState,
    baby: String,
    size: CopySize = CopySize(),
    onBack: () -> Unit = {},
    onChoose: () -> Unit = {},
) {
    val bottom: @Composable () -> Unit = {
        when (state) {
            is CopyState.Ready -> SaveButton("Choose where to save it", onClick = onChoose)
            is CopyState.Done ->
                if (state.at == SavedAt.THIS_PHONE) {
                    Column {
                        SaveButton("Save it somewhere else", onClick = onChoose)
                        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Leave it for now") }
                    }
                } else {
                    SaveButton("Done", onClick = onBack)
                }
            is CopyState.Saving -> Unit
        }
    }
    FormScreen("Save a copy", onBack, bottom = bottom) {
        when (state) {
            is CopyState.Ready -> {
                state.message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
                Body("One file with everything in $baby's log: every entry, every memory and their photos.")
                if (size.photos > 0) SizeCard(size)
                Body(
                    "Put it somewhere off this phone, such as Google Drive. A copy on this phone would be lost " +
                        "with it.",
                )
                Body("Anyone who has the file can read it, so keep it somewhere private.")
                Quiet("Nappy photos are left out for that reason.")
                Quiet(
                    "It is a .zip with two spreadsheet files and a folder of photos. Bring in your history can read " +
                        "it back.",
                )
            }
            is CopyState.Saving ->
                if (state.of == 0) {
                    Working("Saving the copy…")
                } else {
                    Working("Getting photo ${state.photo} of ${state.of}…")
                    Quiet("Keep the app open until this is done.")
                }
            is CopyState.Done -> Saved(state)
        }
    }
}

/** How many photos the copy would hold, and how large they make it. */
@Composable
private fun SizeCard(size: CopySize) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val photos = photosText(size.photos)
            val large = if (size.bytes > 0) "$photos, ${sizeText(size.bytes)}" else photos
            Text(large, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(if (size.new > 0) "${newText(size)} Best on Wi-Fi." else "Best on Wi-Fi.", fontSize = 15.sp)
        }
    }
}

private fun newText(size: CopySize): String =
    when (size.new) {
        size.photos -> "Not in a copy yet."
        1 -> "1 of them is new."
        else -> "${size.new} of them are new."
    }

/** What the parent now has: a copy that outlives the phone, or one that does not. */
@Composable
private fun Saved(copy: CopyState.Done) {
    val onPhone = copy.at == SavedAt.THIS_PHONE
    val title = if (onPhone) "Saved, but only on this phone" else "Copy saved"
    Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 32.dp))
    val photos = if (copy.photos > 0) " and ${photosText(copy.photos)}" else ""
    val drive = if (copy.at == SavedAt.DRIVE) ", in Google Drive" else ""
    Body("${recordsText(copy.records)}$photos$drive, as of ${dateText(copy.on)}.")
    if (copy.missing > 0) {
        Body(
            "It is without ${photosText(copy.missing)} that couldn't be fetched. Save a new copy when " +
                "you are online.",
        )
    }
    // An older copy may be the only place with a photo this one is without.
    val whole = copy.missing == 0 && !copy.olderNeeded
    val older = if (whole) " Then you can delete older copies: this one has everything." else ""
    when (copy.at) {
        SavedAt.THIS_PHONE -> {
            Body(
                "If you lose this phone, you lose this copy too. Save one in a cloud drive, or move the file to a " +
                    "computer.",
            )
            if (copy.remind) Quiet("We'll remind you again in a week.")
        }
        SavedAt.DRIVE -> Body("Drive may still be sending it. Open Drive later to see that the file is there.$older")
        SavedAt.ELSEWHERE ->
            Body("A cloud drive may still be sending it. Open it later to see that the file is there.$older")
    }
    if (!onPhone) {
        Quiet("What you log from now on is not in it, so save a new copy now and then.")
    }
}

@Composable
private fun Body(text: String) = Text(text, fontSize = 15.sp, lineHeight = 22.sp)
