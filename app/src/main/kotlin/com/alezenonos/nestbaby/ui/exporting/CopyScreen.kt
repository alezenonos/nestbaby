package com.alezenonos.nestbaby.ui.exporting

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.alezenonos.nestbaby.exporting.CopyState
import com.alezenonos.nestbaby.exporting.copyFileName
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
    CopyScreen(state, baby.name, back) { picker.launch(copyFileName(LocalDate.now())) }
}

/** The file at [uri] that the phone's save screen gave. */
internal class PickedFile(
    private val resolver: ContentResolver,
    private val uri: Uri,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CopyPlace {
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

/** The screen that saves a copy of [baby]'s log, at [state]. */
@Composable
internal fun CopyScreen(
    state: CopyState,
    baby: String,
    onBack: () -> Unit = {},
    onChoose: () -> Unit = {},
) {
    val bottom: @Composable () -> Unit = {
        when (state) {
            is CopyState.Ready -> SaveButton("Choose where to save it", onClick = onChoose)
            is CopyState.Done -> SaveButton("Done", onClick = onBack)
            is CopyState.Saving -> Unit
        }
    }
    FormScreen("Save a copy", onBack, bottom = bottom) {
        when (state) {
            is CopyState.Ready -> {
                state.message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
                Body("One file with everything in $baby's log: every entry, every memory and their photos.")
                Body("Anyone who has the file can read it, so keep it somewhere private.")
                Quiet("Nappy photos are left out for that reason.")
                Quiet("Next, your phone asks where to put it: a cloud drive, for example, or this phone.")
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
            is CopyState.Done -> {
                val saved = "${recordsText(state.records)} saved"
                Text(saved, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 32.dp))
                if (state.photos > 0) Body("With ${photosText(state.photos)}.")
                if (state.missing > 0) {
                    Body(
                        "It is without ${photosText(state.missing)} that couldn't be fetched. Save a new copy when " +
                            "you are online.",
                    )
                }
                Body(
                    "The file is where you put it, as of ${dateText(
                        state.on,
                    )}. What you log from now on is not in it, so save a new copy now and then.",
                )
            }
        }
    }
}

@Composable
private fun Body(text: String) = Text(text, fontSize = 15.sp, lineHeight = 22.sp)
