package com.alezenonos.nestbaby.ui.printing

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.printing.BLEED
import com.alezenonos.nestbaby.printing.PrintKind
import com.alezenonos.nestbaby.printing.StudioKind
import com.alezenonos.nestbaby.printing.StudioSize
import com.alezenonos.nestbaby.printing.pagesSaved
import com.alezenonos.nestbaby.printing.smallPhotoFillsYear
import com.alezenonos.nestbaby.printing.studioFileName
import com.alezenonos.nestbaby.printing.studioFolderName
import com.alezenonos.nestbaby.printing.studioPagesText
import com.alezenonos.nestbaby.printing.studioQuestion
import com.alezenonos.nestbaby.printing.yearStudioText
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.ShownPhotos
import com.alezenonos.nestbaby.ui.exporting.PickedFile
import com.alezenonos.nestbaby.ui.importing.Quiet
import com.alezenonos.nestbaby.ui.importing.Working
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Making files for a print studio over [saver], of these [memories] of [shown], printed in this [way]. */
@Composable
internal fun StudioHost(
    shown: Shown,
    saver: StudioSaver,
    memories: List<Memory>,
    way: PrintedAs,
    onBack: () -> Unit,
) {
    val state by saver.state.collectAsState()
    var kind by rememberSaveable { mutableStateOf(StudioKind.BOOK) }
    // The label of a standard size, or null for the typed one.
    var picked by rememberSaveable { mutableStateOf<String?>(StudioSize.A4.label) }
    var across by rememberSaveable { mutableStateOf("") }
    var down by rememberSaveable { mutableStateOf("") }
    val typed = TypedSize(across, down).takeIf { picked == null }
    val size = if (typed == null) StudioSize.STANDARD.first { it.label == picked } else typed.size
    val resolver = LocalContext.current.applicationContext.contentResolver
    val make = { size: StudioSize, files: StudioFiles ->
        saver.save(StudioPages(memories, way, size, files, shown.photos))
    }
    val book =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
            if (uri != null && size != null) make(size, StudioBook(resolver, uri))
        }
    val folder =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null && size != null) make(size, StudioFolder(resolver, uri, size, way.kind))
        }
    val back = {
        saver.leave()
        onBack()
    }
    BackHandler(onBack = back)
    val actions =
        StudioActions(
            onBack = back,
            onKind = { kind = it },
            onSize = { picked = it?.label },
            onTyped = {
                across = it.across
                down = it.down
            },
            onChoose = {
                saver.choose()
                if (kind == StudioKind.PICTURES) {
                    folder.launch(null)
                } else {
                    size?.let { book.launch(studioFileName(it, what = way.kind)) }
                }
            },
            onCancel = saver::cancel,
        )
    val choice = StudioChoice(memories.size, kind, size, typed, way.kind)
    FullScreen { StudioScreen(state, choice, actions) }
    (state as? StudioState.Asking)?.let { QuestionDialog(studioQuestion(it.without, it.small), "Save", saver::answer) }
}

/** A page's sides in centimetres as the parent typed them. */
internal class TypedSize(
    val across: String = "",
    val down: String = "",
) {
    val size get() = StudioSize.other(across, down)
}

/**
 * What the parent asks for: [what], from so many [memories], as this [kind] of files, of this [size], which is null
 * while what they [typed] is none; that is null for a standard size.
 */
internal class StudioChoice(
    val memories: Int,
    val kind: StudioKind = StudioKind.BOOK,
    val size: StudioSize? = StudioSize.A4,
    val typed: TypedSize? = null,
    val what: PrintKind = PrintKind.MEMORIES,
) {
    /** Whether there is something to make, and a size for it: the first year can do without a photo. */
    val ready get() = size != null && (memories > 0 || what == PrintKind.FIRST_YEAR)
}

/** What the screen that makes files for a studio can do. */
internal class StudioActions(
    val onBack: () -> Unit = {},
    val onKind: (StudioKind) -> Unit = {},
    val onSize: (StudioSize?) -> Unit = {},
    val onTyped: (TypedSize) -> Unit = {},
    val onChoose: () -> Unit = {},
    val onCancel: () -> Unit = {},
)

/** The screen that makes files for a studio, at [state]. */
@Composable
internal fun StudioScreen(
    state: StudioState,
    choice: StudioChoice,
    actions: StudioActions,
) {
    val bottom: @Composable () -> Unit = {
        when (state) {
            is StudioState.Ready ->
                SaveButton("Choose where to save", enabled = choice.ready, onClick = actions.onChoose)
            is StudioState.Done -> SaveButton("Done", onClick = actions.onBack)
            else -> TextButton(onClick = actions.onCancel) { Text("Cancel", fontSize = 16.sp) }
        }
    }
    FormScreen("Print studio", actions.onBack, bottom = bottom) {
        when (state) {
            is StudioState.Ready -> Choosing(state, choice, actions)
            is StudioState.Making -> {
                Working("Making page ${state.page} of ${state.of}…")
                Quiet("Keep the app open until this is done.")
            }
            is StudioState.Done -> {
                val title = Modifier.padding(top = 32.dp)
                Text(pagesSaved(state.pages), fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = title)
                Body("They are where you put them, ready to send to the studio. Anyone who has them can see them.")
            }
            else -> Working("Getting the photos…")
        }
    }
}

private val StudioProblem.message get() =
    when (this) {
        StudioProblem.NOT_SAVED -> "The pages couldn't be saved. You can try again, or pick another place."
        StudioProblem.OLD_FILE_DAMAGED -> "The new pages weren't saved, and the file in that place may be damaged."
    }

@Composable
private fun Choosing(
    state: StudioState.Ready,
    choice: StudioChoice,
    actions: StudioActions,
) {
    state.problem?.let { Text(it.message, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
    val year = choice.what == PrintKind.FIRST_YEAR
    Body(if (year) yearStudioText(choice.size) else studioPagesText(choice.memories, choice.size))
    Picks("What to make", StudioKind.entries.map { it to it.label }, choice.kind, actions.onKind)
    val sizes = StudioSize.STANDARD.map { it to it.label } + (null to "Other size")
    Picks("Page size", sizes, choice.size.takeIf { choice.typed == null }, actions.onSize)
    choice.typed?.let { SizeFields(it, actions.onTyped) }
    when (choice.kind) {
        StudioKind.BOOK -> Quiet("One file. Each page has 3 mm more on every side, which the studio cuts off.")
        StudioKind.PICTURES -> Quiet("A JPEG picture of each page, in a new folder where you choose.")
    }
    val book = if (year) "" else ", how many pages a book needs and how to send a cover"
    Quiet("Studios differ. Before you order, check the page size$book.")
}

/** Where a parent types the sides of a page that is none of the standard ones. */
@Composable
private fun SizeFields(
    typed: TypedSize,
    onTyped: (TypedSize) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SideField("Width (cm)", typed.across, Modifier.weight(1f)) { onTyped(TypedSize(it, typed.down)) }
        SideField("Height (cm)", typed.down, Modifier.weight(1f)) { onTyped(TypedSize(typed.across, it)) }
    }
    Quiet("From 5 to 150 cm. For a page on its side, make the width the longer one.")
}

@Composable
private fun SideField(
    label: String,
    typed: String,
    modifier: Modifier,
    onTyped: (String) -> Unit,
) = OutlinedTextField(
    value = typed,
    onValueChange = onTyped,
    label = { Text(label) },
    singleLine = true,
    isError = typed.isNotBlank() && StudioSize.side(typed) == null,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    modifier = modifier,
)

@Composable
private fun <T> Picks(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    // On as many lines as they need, so that none is out of sight.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(value == selected, onClick = { onSelect(value) }, label = { Text(label, fontSize = 15.sp) })
        }
    }
}

@Composable
private fun Body(text: String) = Text(text, fontSize = 15.sp, lineHeight = 22.sp)

/** Where the pages go, and in what form. */
private interface StudioFiles {
    suspend fun write(
        pages: PrintedPages,
        onPage: (Int) -> Unit,
    )

    /** False when an older file was written over. */
    suspend fun discard(): Boolean

    fun close()
}

/** The [chosen] memories, printed in this [way] on pages of this [size], into [files]. */
private class StudioPages(
    private val chosen: List<Memory>,
    private val way: PrintedAs,
    private val size: StudioSize,
    private val files: StudioFiles,
    photos: ShownPhotos?,
) : StudioOrder {
    override val kind = way.kind

    override val smallWillDo = kind == PrintKind.FIRST_YEAR && smallPhotoFillsYear(size)

    private val load: suspend (Photo, PhotoSize) -> ByteArray? = { photo, copy ->
        photos?.picture?.invoke(photo, copy)
    }

    override suspend fun prepare() = prepared(chosen, way.photos, load)

    override suspend fun make(
        memories: List<PrintedMemory>,
        onPage: (Int, Int) -> Unit,
    ): Int {
        val paper = PrintPaper(size.width, size.height, size = size.page)
        val pages = PrintedPages(memories, way.layout, paper, load)
        files.write(pages) { onPage(it + 1, pages.count) }
        return pages.count
    }

    override suspend fun discard() = files.discard()

    override fun close() = files.close()
}

/**
 * Lasting access to a picked place at [uri]: the picker's own ends when the parent closes the app's screen, which must
 * not leave half an album behind.
 */
private class KeptAccess(
    private val resolver: ContentResolver,
    private val uri: Uri,
) {
    init {
        try {
            resolver.takePersistableUriPermission(uri, BOTH_WAYS)
        } catch (_: SecurityException) {
            // This file app gives no lasting access; the picker's own will do while the screen is open.
        }
    }

    fun close() {
        try {
            resolver.releasePersistableUriPermission(uri, BOTH_WAYS)
        } catch (_: SecurityException) {
            // There was no lasting access to give up.
        }
    }

    private companion object {
        const val BOTH_WAYS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}

/** One PDF at [uri], which the phone's save screen made. */
private class StudioBook(
    resolver: ContentResolver,
    uri: Uri,
) : StudioFiles {
    private val access = KeptAccess(resolver, uri)
    private val file = PickedFile(resolver, uri)

    /** Whether the file was empty before anything was written; null while nothing was. */
    private var new: Boolean? = null

    override suspend fun write(
        pages: PrintedPages,
        onPage: (Int) -> Unit,
    ) {
        new = file.isNew()
        file.write { pages.write((0 until pages.count).toList(), it.buffered(), BLEED, onPage) }
    }

    override suspend fun discard(): Boolean {
        if (new ?: file.isNew()) file.delete()
        return new != false
    }

    override fun close() = access.close()
}

/**
 * A picture of each page of [what], in a new folder inside the one at [tree], which the phone's folder picker gave:
 * beside an older album's pictures nobody could tell them apart.
 */
private class StudioFolder(
    private val resolver: ContentResolver,
    private val tree: Uri,
    private val size: StudioSize,
    private val what: PrintKind,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : StudioFiles {
    private val access = KeptAccess(resolver, tree)

    @Volatile private var folder: Uri? = null

    override suspend fun write(
        pages: PrintedPages,
        onPage: (Int) -> Unit,
    ) {
        val picked = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val made =
            withContext(io) {
                // Kept at once: a cancel during this would lose what it gives.
                new(picked, DocumentsContract.Document.MIME_TYPE_DIR, studioFolderName(size, what)).also { folder = it }
            }
        pages.pictures(onPage) { number, jpeg ->
            withContext(io) {
                val file = new(made, "image/jpeg", studioFileName(size, number + 1, what))
                val out = resolver.openOutputStream(file) ?: throw IOException(NO_FILE)
                out.use { it.write(jpeg) }
            }
        }
    }

    private fun new(
        inside: Uri,
        type: String,
        name: String,
    ): Uri = DocumentsContract.createDocument(resolver, inside, type, name) ?: throw IOException(NO_FILE)

    override suspend fun discard(): Boolean {
        withContext(io) { folder?.let { DocumentsContract.deleteDocument(resolver, it) } }
        return true
    }

    override fun close() = access.close()

    private companion object {
        const val NO_FILE = "No file in the picked folder"
    }
}
