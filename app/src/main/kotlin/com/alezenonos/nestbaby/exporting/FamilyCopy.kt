package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.logbook.ANOTHER_APP
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.Sex
import com.alezenonos.nestbaby.logbook.instantOrNull
import com.alezenonos.nestbaby.logbook.loggerOf
import com.alezenonos.nestbaby.logbook.toEntry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.OutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Whose log a copy is of. */
data class CopiedBaby(
    val name: String,
    val birthDate: LocalDate,
    val sex: Sex?,
)

/** The name a copy saved on [day] starts with; the parent can change it. */
fun copyFileName(day: LocalDate): String = "nestbaby-copy-$day.zip"

private val TIME = DateTimeFormatter.ofPattern("HH:mm")

/**
 * A family's log as one file it can keep: a zip with a table of entries, a table of memories and a note
 * on what they mean. The first columns are for people; the last ones hold each record exactly, so the
 * app can bring it back. Names are taken from [context], [baby]'s log is copied as of [day].
 */
class FamilyCopy(
    private val context: LogContext,
    private val baby: CopiedBaby,
    private val entries: List<EntryRow>,
    private val memories: List<MemoryRow>,
    private val day: LocalDate,
) {
    /** How many records are in it. */
    val size: Int get() = entries.size + memories.size

    /** Writes the zip to [output] and closes it. */
    fun writeTo(output: OutputStream) =
        ZipOutputStream(output).use { zip ->
            val oldestFirst = entries.sortedBy { instantOrNull(it.occurredAt) }
            zip.add(ENTRIES_FILE, csvText(listOf(ENTRY_COLUMNS) + oldestFirst.map(::line)))
            zip.add(MEMORIES_FILE, csvText(listOf(MEMORY_COLUMNS) + memories.sortedBy { it.occurredOn }.map(::line)))
            zip.add(READ_ME_FILE, readMe())
        }

    private fun line(row: EntryRow): List<String> {
        val zone = runCatching { ZoneId.of(row.timeZone) }.getOrDefault(ZoneOffset.UTC)
        val at = instantOrNull(row.occurredAt)?.atZone(zone)
        val shown = row.toEntry(context, zone)?.readable(row.details)
        return listOf(
            at?.toLocalDate()?.toString().orEmpty(),
            at?.format(TIME).orEmpty(),
            row.type.replaceFirstChar { it.uppercase() },
            shown?.detail.orEmpty(),
            shown?.amount.orEmpty(),
            shown?.note.orEmpty(),
            if (row.importId == null) context.nameOf(row.authorId) else context.loggerOf(row.details),
            baby.name,
            row.timeZone,
            row.id,
            row.type,
            row.occurredAt,
            row.endedAt.orEmpty(),
            row.details,
        )
    }

    private fun line(row: MemoryRow): List<String> {
        val photos = row.photoNames?.let { runCatching { Json.parseToJsonElement(it).jsonArray }.getOrNull() }
        val data =
            buildJsonObject {
                put(MEMORY_TITLE, row.title)
                put(MEMORY_DATE, row.occurredOn)
                row.note?.let { put(MEMORY_NOTE, it) }
                photos?.let { put(MEMORY_PHOTOS, it) }
            }
        return listOf(
            row.occurredOn,
            row.title,
            row.note.orEmpty(),
            if (row.importId == null) context.nameOf(row.authorId) else ANOTHER_APP,
            photos.orEmpty().mapNotNull(::name).joinToString(", "),
            baby.name,
            row.id,
            data.toString(),
        )
    }

    private fun name(photo: JsonElement): String? = runCatching { photo.jsonPrimitive.contentOrNull }.getOrNull()

    private fun readMe(): String {
        val sex = baby.sex?.let { " (${it.label.lowercase()})" }.orEmpty()
        return """
            |A copy of the nestbaby log of ${baby.name}$sex, born ${baby.birthDate}, saved on $day.
            |
            |Anyone who has this file can read it. Keep it somewhere private.
            |
            |$ENTRIES_FILE has one row for each feed, nappy, medicine, temperature, vaccine and measurement.
            |$MEMORIES_FILE has one row for each memory. Both open in any spreadsheet app.
            |
            |Dates are year-month-day. Times are on the clock of the place where the entry was logged; "$TIME_ZONE"
            |says which. A text that starts with =, +, - or @ has an apostrophe before it, so that a spreadsheet
            |does not take it for a formula.
            |
            |To put the records back into nestbaby, open the Family tab, tap "Bring in your history" and choose
            |the whole .zip file. Records that are still there stay as they are. The app reads the columns from
            |"$RECORD_ID" on, so a change made in the other columns does not come back with them. Only "$LOGGED_BY"
            |is read as well: an entry comes back under that name while someone in the family has it.
            |
            """.trimMargin().replace("\n", "\r\n")
    }

    private companion object {
        val ENTRY_COLUMNS =
            listOf("Date", "Time", "Kind", "Detail", "Amount", "Note", LOGGED_BY, BABY, TIME_ZONE) +
                listOf(RECORD_ID, RECORD_TYPE, MOMENT, ENDED, DATA)
        val MEMORY_COLUMNS = listOf("Date", "Title", "Note", "Written by", "Photos", BABY, RECORD_ID, DATA)
    }
}

private fun ZipOutputStream.add(
    name: String,
    text: String,
) {
    putNextEntry(ZipEntry(name))
    write(text.toByteArray())
    closeEntry()
}
