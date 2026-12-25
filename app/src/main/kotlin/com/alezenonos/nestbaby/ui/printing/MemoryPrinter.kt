package com.alezenonos.nestbaby.ui.printing

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.print.PrintManager
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.printing.missingQuestion
import com.alezenonos.nestbaby.ui.Shown
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Memories ready to print, [without] so many of their photos. */
internal class ReadyToPrint(
    val memories: List<PrintedMemory>,
    val without: Int,
)

/** These memories with those of their photos that [load] gives as pictures, and how many it does not. */
internal suspend fun readyToPrint(
    memories: List<Memory>,
    photosOf: (Memory) -> List<Photo>,
    load: suspend (Photo) -> ByteArray?,
): ReadyToPrint {
    var without = 0
    val printed =
        memories.map { memory ->
            val photos = photosOf(memory)
            val had = photos.mapNotNull { photo -> load(photo)?.shape()?.let { PrintedPhoto(photo, it) } }
            without += photos.size - had.size
            PrintedMemory(memory, had)
        }
    return ReadyToPrint(printed, without)
}

/** The width over the height of the picture in this file; null when it holds none. */
private fun ByteArray.shape(): Float? {
    val about = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(this, 0, size, about)
    return if (about.outWidth > 0 && about.outHeight > 0) about.outWidth.toFloat() / about.outHeight else null
}

/** Prints memories: gets their photos, asks when some are missing, then opens the phone's print screen. */
@Stable
internal class MemoryPrinter(
    private val scope: CoroutineScope,
    private val prepare: suspend (List<Memory>) -> ReadyToPrint,
    private val open: (List<PrintedMemory>) -> Unit,
) {
    private var job by mutableStateOf<Job?>(null)

    /** Whether the photos are being fetched. */
    val busy get() = job != null

    /** What waits for the parent to say whether to print without some photos. */
    var asking by mutableStateOf<ReadyToPrint?>(null)
        private set

    fun print(memories: List<Memory>) {
        if (busy) return
        job =
            scope.launch {
                try {
                    val ready = prepare(memories)
                    if (ready.without == 0) open(ready.memories) else asking = ready
                } finally {
                    job = null
                }
            }
    }

    /** The parent's answer: print what there is, or not at all. */
    fun answer(print: Boolean) {
        val ready = asking
        asking = null
        if (print && ready != null) open(ready.memories)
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

/** What prints the memories of [shown]; null on a phone that cannot print. */
@Composable
internal fun rememberMemoryPrinter(shown: Shown): MemoryPrinter? {
    val activity = LocalActivity.current
    val manager = remember(activity) { activity?.printing() } ?: return null
    val scope = rememberCoroutineScope()
    val now by rememberUpdatedState(shown)
    return remember(manager, scope) {
        val load: suspend (Photo) -> ByteArray? = { now.photos?.printed?.invoke(it) }
        MemoryPrinter(scope, { prepared(it, now, load) }) { memories ->
            val name = memories.singleOrNull()?.memory?.title ?: "${now.babyName}'s memories"
            val me = now.family?.view?.let { it.nameOf(it.userId) }
            manager.print(name, MemoryPrintAdapter(memories, PrintedFor(now.born, me), "$name.pdf", load), null)
        }
    }
}

private suspend fun prepared(
    memories: List<Memory>,
    shown: Shown,
    load: suspend (Photo) -> ByteArray?,
    worker: CoroutineDispatcher = Dispatchers.Default,
) = withContext(worker) { readyToPrint(memories, { shown.photos?.of(it.id).orEmpty() }, load) }

/** Asks whether to print without the photos this phone does not have. */
@Composable
internal fun AskAboutMissing(printer: MemoryPrinter) {
    val ready = printer.asking ?: return
    MissingPhotosDialog(ready.without, printer::answer)
}

@Composable
internal fun MissingPhotosDialog(
    count: Int,
    onAnswer: (Boolean) -> Unit,
) = AlertDialog(
    onDismissRequest = { onAnswer(false) },
    text = { Text(missingQuestion(count), fontSize = 16.sp) },
    confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text("Print") } },
    dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text("Cancel") } },
)
