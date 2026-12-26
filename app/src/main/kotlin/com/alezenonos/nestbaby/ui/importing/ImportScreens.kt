package com.alezenonos.nestbaby.ui.importing

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.importing.ImportBatch
import com.alezenonos.nestbaby.importing.ImportFile
import com.alezenonos.nestbaby.importing.ImportFlow
import com.alezenonos.nestbaby.importing.ImportState
import com.alezenonos.nestbaby.importing.ImportStep
import com.alezenonos.nestbaby.importing.ImportSummary
import com.alezenonos.nestbaby.importing.comingBackText
import com.alezenonos.nestbaby.importing.doneText
import com.alezenonos.nestbaby.importing.doublesText
import com.alezenonos.nestbaby.importing.fileText
import com.alezenonos.nestbaby.importing.hereText
import com.alezenonos.nestbaby.importing.importDetail
import com.alezenonos.nestbaby.importing.importTitle
import com.alezenonos.nestbaby.importing.messageText
import com.alezenonos.nestbaby.importing.readImportFile
import com.alezenonos.nestbaby.importing.recordsText
import com.alezenonos.nestbaby.importing.saveLabel
import com.alezenonos.nestbaby.importing.title
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.photos.PhoneFolder
import com.alezenonos.nestbaby.photos.SavedPhotosFlow
import com.alezenonos.nestbaby.photos.SavedPhotosState
import com.alezenonos.nestbaby.photos.SavedPhotosStep
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.Choices
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.SectionLabel
import com.alezenonos.nestbaby.ui.theme.Muted
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.ZoneId

// Some file apps give an exported CSV no type of its own, so every file is offered and the reader decides.
internal val ANY_FILE = arrayOf("*/*")

private val NOTHING_MISSING = MutableStateFlow(emptyList<String>())

/** Bringing in history over [flow], and its saved photos over [saved], into the log of the baby called [baby]. */
@Composable
internal fun ImportHost(
    flow: ImportFlow,
    saved: SavedPhotosFlow?,
    baby: String,
    onBack: () -> Unit,
) {
    val state by flow.state.collectAsState()
    val imports by flow.imports.collectAsState()
    val resolver = LocalContext.current.contentResolver
    val app = LocalContext.current.applicationContext
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { flow.read { resolver.read(it) } }
        }
    val folder =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            uri?.let { saved?.choose(PhoneFolder(app.contentResolver, it)) }
        }
    val photos = saved?.state?.collectAsState()?.value ?: SavedPhotosState()
    val missing by (saved?.missing ?: NOTHING_MISSING).collectAsState()
    if (saved != null && photos.step != SavedPhotosStep.Idle) {
        // Photos being added go on whatever the parent does.
        val leave = { if (photos.step is SavedPhotosStep.Adding) onBack() else saved.forget() }
        BackHandler(onBack = leave)
        SavedPhotosScreen(photos, SavedPhotosActions(leave, { folder.launch(null) }, saved::add))
        return
    }
    // From the summary, back is to choosing a file; saving goes on whatever the parent does.
    val back = {
        val inSummary = state.step is ImportStep.Summary
        if (state.step != ImportStep.Saving) flow.forget()
        if (!inSummary) onBack()
    }
    BackHandler(onBack = back)
    val actions =
        ImportActions(
            onBack = back,
            onChoose = { picker.launch(ANY_FILE) },
            answers = ImportAnswers(flow::answer, flow::leaveOut),
            onSave = flow::save,
            onUndo = { if (it.undoneAt == null) flow.undo(it.id) else flow.bringBack(it.id) },
            photos = PhotosOffer(missing, photos.message) { folder.launch(null) },
        )
    ImportScreen(state, imports, baby, actions)
}

internal suspend fun ContentResolver.read(
    uri: Uri,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
): ImportFile =
    withContext(dispatcher) {
        openInputStream(uri)?.use { readImportFile(it, getType(uri)) }
            ?: throw IOException("No file at the picked place")
    }

/** What the parent says on the summary: which milk, and whether to leave a likely double out. */
internal class ImportAnswers(
    val onMilk: (Milk) -> Unit = {},
    val onLeaveOut: (id: String, leave: Boolean) -> Unit = { _, _ -> },
)

/**
 * What the import screen's buttons do; [onUndo] undoes an import, or brings an undone one back, and [photos]
 * offers to add saved photos.
 */
internal class ImportActions(
    val onBack: () -> Unit = {},
    val onChoose: () -> Unit = {},
    val answers: ImportAnswers = ImportAnswers(),
    val onSave: () -> Unit = {},
    val onUndo: (ImportBatch) -> Unit = {},
    val photos: PhotosOffer? = null,
)

/** The import screen at [state]'s step, over the family's earlier [imports]. */
@Composable
internal fun ImportScreen(
    state: ImportState,
    imports: List<ImportBatch>,
    baby: String,
    actions: ImportActions,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val step = state.step
    FormScreen("Bring in your history", actions.onBack, bottom = { Bottom(step, actions) }) {
        val message = messageText(state.message, photosMissing = !actions.photos?.missing.isNullOrEmpty())
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
        when (step) {
            ImportStep.Choose -> {
                Choose(imports, zone, actions.onUndo)
                actions.photos?.let { SavedPhotosOffer(it) }
            }
            ImportStep.Reading -> Working("Reading the file…")
            ImportStep.Saving -> Working("Saving on this phone…")
            is ImportStep.Summary -> Summary(step.summary, baby, actions.answers)
            is ImportStep.Done -> Done(step)
        }
    }
}

@Composable
private fun Bottom(
    step: ImportStep,
    actions: ImportActions,
) {
    when (step) {
        ImportStep.Choose -> SaveButton("Choose the file", onClick = actions.onChoose)
        is ImportStep.Summary -> {
            val summary = step.summary
            SaveButton(saveLabel(summary.fresh, summary.comingBack), summary.canSave, actions.onSave)
        }
        is ImportStep.Done -> SaveButton("Done", onClick = actions.onBack)
        ImportStep.Reading, ImportStep.Saving -> Unit
    }
}

@Composable
private fun Choose(
    imports: List<ImportBatch>,
    zone: ZoneId,
    onUndo: (ImportBatch) -> Unit,
) {
    Text(
        "In your other baby app, export your data as a CSV file and save it on this phone. Then choose it here. " +
            "You will see what is in it before anything is saved.",
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
    Quiet("You can also choose a copy saved from this app: pick the whole .zip file.")
    Quiet("The file itself stays on this phone. Choosing a newer file later adds only what is new.")
    if (imports.isEmpty()) return
    SectionLabel("Brought in so far")
    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            imports.forEach { batch ->
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(importTitle(batch, zone), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Quiet(importDetail(batch))
                    }
                    val action = if (batch.undoneAt == null) "Undo" else "Bring back"
                    TextButton(onClick = { onUndo(batch) }) { Text(action) }
                }
            }
        }
    }
    Quiet("Undo hides what an import brought in, for the whole family. Nothing else changes.")
}

@Composable
internal fun Working(text: String) {
    Column(modifier = Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text, fontSize = 16.sp)
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Summary(
    summary: ImportSummary,
    baby: String,
    answers: ImportAnswers,
) {
    summary.babyInFile?.let { Text("The file is about $it. It goes into $baby's log.", fontSize = 15.sp) }
    if (summary.counts.isNotEmpty()) Counts("New", summary.counts)
    if (summary.alreadyHere > 0) {
        Quiet("${recordsText(summary.alreadyHere)} already here. They stay as they are.")
    }
    if (summary.comingBack > 0) {
        Quiet(comingBackText(summary.comingBack, summary.notInFile))
    }
    if (summary.milkToAsk > 0) {
        val question =
            if (summary.milkToAsk == 1) {
                "1 bottle does not say which milk it held. Which was it?"
            } else {
                "${summary.milkToAsk} bottles do not say which milk they held. Which was it usually?"
            }
        SectionLabel("Which milk?")
        Text(question, fontSize = 15.sp)
        Choices(Milk.entries.map { it to it.label }, summary.milk) { milk -> milk?.let(answers.onMilk) }
    }
    if (summary.doubles.isNotEmpty()) Doubles(summary, answers.onLeaveOut)
    if (summary.leftOut.isNotEmpty()) Counts("Left out", summary.leftOut)
    if (summary.photos > 0) {
        val photos = if (summary.photos == 1) "1 photo is" else "${summary.photos} photos are"
        Quiet(
            "$photos named in the file. The pictures come in a second step: once this is saved, open this screen " +
                "again to add them from a folder.",
        )
    }
}

// More at once would make the screen slow.
private const val SHOWN_AT_ONCE = 100

/** The new records that look like ones already in the log, each with a tick while it is left out. */
@Composable
private fun Doubles(
    summary: ImportSummary,
    onLeaveOut: (id: String, leave: Boolean) -> Unit,
) {
    var shown by rememberSaveable { mutableIntStateOf(SHOWN_AT_ONCE) }
    SectionLabel("Already in the log?")
    Text(doublesText(summary.doubles.size), fontSize = 15.sp, lineHeight = 22.sp)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            summary.doubles.take(shown).forEach { double ->
                val left = double.id !in summary.separate
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .toggleable(left, role = Role.Checkbox) { onLeaveOut(double.id, it) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = left, onCheckedChange = null)
                    Column {
                        Text(double.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Quiet(double.fileText)
                        Quiet(double.hereText)
                    }
                }
            }
        }
    }
    val more = summary.doubles.size - shown
    if (more > 0) TextButton(onClick = { shown += SHOWN_AT_ONCE }) { Text("Show more ($more not shown)") }
}

/** A card of names and how many there are of each. */
@Composable
private fun Counts(
    title: String,
    counts: List<Pair<String, Int>>,
) {
    SectionLabel(title)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            counts.forEach { (name, count) ->
                Row {
                    Text(name.replaceFirstChar { it.uppercase() }, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text("$count", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun Done(done: ImportStep.Done) {
    Text(doneText(done), fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 32.dp))
    if (done.added + done.broughtBack == 0) return
    Text(
        "You can see them in the Timeline and in Memories now. They are sent to your family's other phones while " +
            "the app is open and online, which can take a few minutes.",
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
    Quiet("Changed your mind? Open this screen again to undo it.")
}

@Composable
internal fun Quiet(text: String) = Text(text, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
