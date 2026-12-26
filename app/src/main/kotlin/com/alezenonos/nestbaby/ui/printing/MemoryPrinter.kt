package com.alezenonos.nestbaby.ui.printing

import android.app.Activity
import android.content.pm.PackageManager
import android.print.PrintManager
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.pictureSize
import com.alezenonos.nestbaby.printing.PrintKind
import com.alezenonos.nestbaby.printing.missingQuestion
import com.alezenonos.nestbaby.ui.Shown
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Memories ready to print, [without] so many of their photos. */
internal class ReadyToPrint(
    val memories: List<PrintedMemory>,
    val without: Int,
)

/**
 * These memories with those of their photos that [load] gives as pictures, and how many it does not. A photo whose
 * large copy cannot be had prints from its small one, and that is settled here: printing does not try again.
 */
internal suspend fun readyToPrint(
    memories: List<Memory>,
    photosOf: (Memory) -> List<Photo>,
    load: suspend (Photo, PhotoSize) -> ByteArray?,
): ReadyToPrint {
    var without = 0
    val printed =
        memories.map { memory ->
            val photos = photosOf(memory)
            val had =
                photos.mapNotNull { photo ->
                    listOf(PhotoSize.FULL, PhotoSize.SMALL).firstNotNullOfOrNull { size ->
                        load(photo, size)?.shape()?.let { PrintedPhoto(photo, size, it) }
                    }
                }
            without += photos.size - had.size
            PrintedMemory(memory, had)
        }
    return ReadyToPrint(printed, without)
}

/** The width over the height of the picture in this file; null when it holds none. */
private fun ByteArray.shape(): Float? = pictureSize()?.let { it.width.toFloat() / it.height }

/** Prints memories: gets their photos, asks when some are missing, then opens the phone's print screen. */
@Stable
internal class MemoryPrinter(
    private val scope: CoroutineScope,
    private val prepare: suspend (List<Memory>) -> ReadyToPrint,
    private val open: (List<PrintedMemory>) -> Unit,
) {
    private var job: Job? = null

    /** Whether the photos are being fetched. */
    var fetching by mutableStateOf(false)
        private set

    /** What waits for the parent to say whether to print without some photos. */
    var asking by mutableStateOf<ReadyToPrint?>(null)
        private set

    fun print(memories: List<Memory>) {
        if (job?.isActive == true) return
        job =
            scope.launch {
                val ready =
                    try {
                        fetching = true
                        prepare(memories)
                    } finally {
                        fetching = false
                    }
                if (ready.without == 0) {
                    open(ready.memories)
                    // The print screen takes a moment to cover the button, and a second tap would open another.
                    delay(OPENING)
                } else {
                    asking = ready
                }
            }
    }

    /** Stops fetching the photos, and prints nothing. */
    fun cancel() {
        job?.cancel()
    }

    /** The parent's answer: print what there is, or not at all. */
    fun answer(print: Boolean) {
        val ready = asking
        asking = null
        if (print && ready != null) open(ready.memories)
    }

    private companion object {
        val OPENING = 1.seconds
    }
}

/** Whether this phone can print. */
@Composable
internal fun canPrint(): Boolean = LocalActivity.current?.printing() != null

private fun Activity.printing(): PrintManager? =
    if (packageManager.hasSystemFeature(PackageManager.FEATURE_PRINTING)) {
        getSystemService(PrintManager::class.java)
    } else {
        null
    }

/** How chosen memories print: which of their [photos], by what [layout], and the [name] the phone gives the print. */
internal class PrintedAs(
    val photos: (Memory) -> List<Photo>,
    val name: (List<PrintedMemory>) -> String,
    val layout: PageLayout,
    val kind: PrintKind = PrintKind.MEMORIES,
)

/** Each memory on a page of its own, with all its photos. */
internal fun Shown.asMemories() =
    PrintedAs(
        photos = { photos?.of(it.id).orEmpty() },
        name = { it.singleOrNull()?.memory?.title ?: "$babyName's memories" },
        layout = memoryLayout(PrintedFor(born, me)),
    )

/** What prints memories of [shown] in this [way]; null on a phone that cannot print. */
@Composable
internal fun rememberMemoryPrinter(
    shown: Shown,
    way: PrintedAs = shown.asMemories(),
): MemoryPrinter? {
    val activity = LocalActivity.current
    val manager = remember(activity) { activity?.printing() } ?: return null
    val scope = rememberCoroutineScope()
    val photos by rememberUpdatedState(shown.photos)
    val now by rememberUpdatedState(way)
    return remember(manager, scope) {
        val load: suspend (Photo, PhotoSize) -> ByteArray? = { photo, size -> photos?.picture?.invoke(photo, size) }
        MemoryPrinter(scope, { prepared(it, now.photos, load) }) { memories ->
            val name = now.name(memories)
            manager.print(name, MemoryPrintAdapter(memories, now.layout, "$name.pdf", load), null)
        }
    }
}

/** The signed-in parent's own name, for the words on paper. */
internal val Shown.me get() = family?.view?.let { it.nameOf(it.userId) }

/** These [memories] with those of their photos ([photosOf]) that [load] can get. */
internal suspend fun prepared(
    memories: List<Memory>,
    photosOf: (Memory) -> List<Photo>,
    load: suspend (Photo, PhotoSize) -> ByteArray?,
    worker: CoroutineDispatcher = Dispatchers.Default,
) = withContext(worker) { readyToPrint(memories, photosOf, load) }

/** What [printer] has to say: that it is getting the photos, once that takes a while, and which it could not get. */
@Composable
internal fun PrinterDialogs(printer: MemoryPrinter) {
    if (printer.fetching) {
        var slow by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(SLOW)
            slow = true
        }
        if (slow) GettingPhotosDialog(printer::cancel)
    }
    printer.asking?.let { MissingPhotosDialog(it.without, printer::answer) }
}

private val SLOW = 400.milliseconds

@Composable
internal fun GettingPhotosDialog(onCancel: () -> Unit) =
    AlertDialog(
        onDismissRequest = onCancel,
        text = { Text("Getting the photos…", fontSize = 16.sp) },
        confirmButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
        // A tap beside it is easily made by accident; Back and Cancel stop it.
        properties = DialogProperties(dismissOnClickOutside = false),
    )

@Composable
internal fun MissingPhotosDialog(
    count: Int,
    onAnswer: (Boolean) -> Unit,
) = QuestionDialog(missingQuestion(count), "Print", onAnswer)

@Composable
internal fun QuestionDialog(
    question: String,
    goOn: String,
    onAnswer: (Boolean) -> Unit,
) = AlertDialog(
    onDismissRequest = { onAnswer(false) },
    text = { Text(question, fontSize = 16.sp) },
    confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text(goOn) } },
    dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text("Cancel") } },
)
