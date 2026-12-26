package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.instantOrNull
import com.alezenonos.nestbaby.logbook.timeText
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.ZoneId
import java.util.Locale

/** "5,105 records". */
fun recordsText(count: Int): String {
    val noun = if (count == 1) "record" else "records"
    return String.format(Locale.ROOT, "%,d %s", count, noun)
}

/** An import in the list of earlier ones, by its day on a phone in [zone]. */
fun importTitle(
    batch: ImportBatch,
    zone: ZoneId,
): String =
    instantOrNull(batch.createdAt)?.let { "Brought in on ${dateText(it.atZone(zone).toLocalDate())}" }
        ?: "Brought in earlier"

/** How much the import holds, and whether it shows. */
fun importDetail(batch: ImportBatch): String {
    val records = recordsText(batch.records)
    return if (batch.undoneAt == null) records else "Undone: $records hidden"
}

/** What the summary's button will do. */
fun saveLabel(
    fresh: Int,
    comingBack: Int,
): String =
    when {
        fresh == 0 && comingBack == 0 -> "Nothing new to bring in"
        comingBack == 0 -> "Bring in ${recordsText(fresh)}"
        fresh == 0 -> "Bring back ${recordsText(comingBack)}"
        else -> "Bring in ${String.format(Locale.ROOT, "%,d", fresh)} and bring back ${recordsText(comingBack)}"
    }

/** That [count] records of undone imports show again, [notInFile] of which the chosen file does not have. */
fun comingBackText(
    count: Int,
    notInFile: Int,
): String {
    val back = "${recordsText(count)} from an import you undid will show again"
    return if (notInFile == 0) "$back." else "$back: all of it, not only the records in this file."
}

/** What an import did, once saved. */
fun doneText(done: ImportStep.Done): String =
    listOfNotNull(
        "${recordsText(done.added)} brought in".takeIf { done.added > 0 },
        "${recordsText(done.broughtBack)} ${if (done.broughtBack == 1) "is" else "are"} back"
            .takeIf { done.broughtBack > 0 },
        "${done.leftOut} left out".takeIf { done.leftOut > 0 },
    ).joinToString(", ").ifEmpty { "Everything in this file is already here" }

/** What the summary says over [count] likely doubles. */
fun doublesText(count: Int): String =
    if (count == 1) {
        "1 of the new records looks like one already in the log, at nearly the same time. A ticked record is left " +
            "out, so nothing counts twice. Untick it if it was separate."
    } else {
        "$count of the new records look like ones already in the log, at nearly the same time. Ticked records are " +
            "left out, so nothing counts twice. Untick any that were separate."
    }

/** The new record, without a milk the file does not say. */
val LikelyDouble.title: String get() = if (saysMilk) inFile.line else inFile.title

/** When the new record was, by the file. */
val LikelyDouble.fileText: String get() = "In the file: ${dateText(inFile.at.toLocalDate())}, ${timeText(inFile.at)}"

/** The record in the log it looks like; its date only when that is another one. */
val LikelyDouble.hereText: String
    get() {
        val day = here.at.toLocalDate().takeIf { it != inFile.at.toLocalDate() }
        return "Here: ${listOfNotNull(day?.let(::dateText), timeText(here.at), here.line).joinToString(", ")}"
    }

private val Entry.line get() = "$title · $detail"

/** What the import screen says for [message]: with [photosMissing], it also offers a folder of photos to point to. */
fun messageText(
    message: String?,
    photosMissing: Boolean,
): String? =
    if (message == A_PHOTO && photosMissing) {
        "That's a photo. To add photos to your memories, tap “Choose the photo folder” further down."
    } else {
        message
    }

/** The largest file read: many years of records, but not a video picked by mistake. */
const val MAX_FILE_BYTES = 20 * 1024 * 1024

/** The text in [input]; throws when it holds more than [limit] bytes. */
fun readFile(
    input: InputStream,
    limit: Int = MAX_FILE_BYTES,
): String {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        bytes.write(buffer, 0, count)
        if (bytes.size() > limit) throw IOException("The file is over $limit bytes")
    }
    return bytes.toByteArray().toString(Charsets.UTF_8)
}
