package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.exporting.BABY
import com.alezenonos.nestbaby.exporting.DATA
import com.alezenonos.nestbaby.exporting.ENDED
import com.alezenonos.nestbaby.exporting.HEALTH_AUDIENCE
import com.alezenonos.nestbaby.exporting.HEALTH_CREAM
import com.alezenonos.nestbaby.exporting.HEALTH_CREAM_WHEN
import com.alezenonos.nestbaby.exporting.HEALTH_ENDED
import com.alezenonos.nestbaby.exporting.HEALTH_KIND
import com.alezenonos.nestbaby.exporting.HEALTH_NAME
import com.alezenonos.nestbaby.exporting.HEALTH_NOTE
import com.alezenonos.nestbaby.exporting.LOGGED_BY
import com.alezenonos.nestbaby.exporting.MEMORY_DATE
import com.alezenonos.nestbaby.exporting.MEMORY_FESTIVE
import com.alezenonos.nestbaby.exporting.MEMORY_NOTE
import com.alezenonos.nestbaby.exporting.MEMORY_PHOTOS
import com.alezenonos.nestbaby.exporting.MEMORY_TITLE
import com.alezenonos.nestbaby.exporting.MOMENT
import com.alezenonos.nestbaby.exporting.RECORD_ID
import com.alezenonos.nestbaby.exporting.RECORD_TYPE
import com.alezenonos.nestbaby.exporting.TIME_ZONE
import com.alezenonos.nestbaby.exporting.unguarded
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.HealthRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MEMORY_NOTE_LIMIT
import com.alezenonos.nestbaby.logbook.MEMORY_TITLE_LIMIT
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.canBeSaved
import com.alezenonos.nestbaby.logbook.instantOrNull
import com.alezenonos.nestbaby.logbook.optional
import com.alezenonos.nestbaby.logbook.text
import com.alezenonos.nestbaby.logbook.toEntry
import com.alezenonos.nestbaby.logbook.toMemory
import com.alezenonos.nestbaby.logbook.withLogger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.time.ZoneId
import java.time.ZoneOffset
import com.alezenonos.nestbaby.logbook.Milk as LoggedMilk

private const val UNREADABLE_RECORD = "record this app cannot read"

/**
 * A copy saved from this app, from the text of its tables; [healthCsv] is null in a copy from before the baby
 * had a health profile. Only the columns that hold the records
 * exactly are read, and of the ones for people only who logged an entry.
 *
 * @throws IllegalArgumentException if one of them is not such a table.
 */
internal class SavedCopy(
    entriesCsv: String,
    memoriesCsv: String,
    healthCsv: String? = null,
) : ImportFile {
    private val entries = table(entriesCsv, setOf(RECORD_ID, RECORD_TYPE, MOMENT, ENDED, TIME_ZONE, DATA))
    private val memories = table(memoriesCsv, setOf(RECORD_ID, DATA))
    private val health = healthCsv?.let { table(it, setOf(RECORD_ID, DATA)) }.orEmpty()

    private val names = (entries + memories + health).mapNotNull { row -> row[BABY]?.ifBlank { null } }.distinct()

    override val baby = names.firstOrNull()

    // A family has one baby and a copy names it on every record: two names are two copies put together.
    override val babies = names.size.coerceAtLeast(1)

    override val savedCopy = true

    override val photos: Int
        get() = memories.sumOf { row -> photoNames(json(row)).orEmpty().size }

    override fun rows(
        context: LogContext,
        importId: String,
        unsaidMilk: LoggedMilk?,
        known: Set<String>,
    ): ImportedRows {
        val restore = Restore(context, importId, known)
        val entryRows = entries.mapNotNull(restore::entry).distinctBy { it.id }
        val memoryRows = memories.mapNotNull(restore::memory).distinctBy { it.id }
        val healthRows = health.mapNotNull(restore::health).distinctBy { it.id }
        return ImportedRows(entryRows, memoryRows, restore.leftOut.groupingBy { it }.eachCount(), healthRows)
    }
}

/** Turns the copy's rows into records of [context]'s family, noting why any was [leftOut]. */
private class Restore(
    private val context: LogContext,
    private val importId: String,
    private val known: Set<String>,
) {
    val leftOut = mutableListOf<String>()

    fun entry(row: Map<String, String>): EntryRow? {
        if (row.isEmpty()) return null.unless(UNREADABLE_RECORD)
        val id = row.getValue(RECORD_ID)
        val at = instantOrNull(row[MOMENT])
        val ended = instantOrNull(row[ENDED])
        val zone = runCatching { ZoneId.of(row.getValue(TIME_ZONE)) }.getOrNull()
        val record =
            EntryRow(
                id = idHere(id),
                familyId = context.familyId,
                childId = context.childId,
                type = row.getValue(RECORD_TYPE),
                occurredAt = at.toString(),
                timeZone = zone?.id.orEmpty(),
                details = row.getValue(DATA),
                authorId = context.authorId,
                endedAt = ended?.toString(),
                importId = importId,
            )
        val entry = record.toEntry(context, ZoneOffset.UTC)
        val reason =
            when {
                id.isBlank() -> NO_IDENTIFIER
                entry == null || zone == null || ended?.isBefore(at) == true -> UNREADABLE_RECORD
                // Brought back, it would start its timer again.
                (entry as? Entry.Breastfeed)?.running == true && id !in known -> "breastfeed that was still being timed"
                else -> null
            }
        // The server only takes records written by whoever sends them, so who logged it goes in the details.
        val logger = row[LOGGED_BY]?.let(context::memberNamed)
        val named = record.copy(details = if (reason == null) withLogger(record.details, logger) else record.details)
        return named.unless(reason)
    }

    fun memory(row: Map<String, String>): MemoryRow? {
        if (row.isEmpty()) return null.unless(UNREADABLE_RECORD)
        val id = row.getValue(RECORD_ID)
        val data = json(row)
        val record =
            runCatching {
                MemoryRow(
                    id = idHere(id),
                    familyId = context.familyId,
                    childId = context.childId,
                    title = data.text(MEMORY_TITLE),
                    occurredOn = data.text(MEMORY_DATE),
                    note = data.optional(MEMORY_NOTE),
                    authorId = context.authorId,
                    importId = importId,
                    photoNames = photoNames(data)?.toString(),
                    festive = Festive.of(data.optional(MEMORY_FESTIVE))?.key,
                )
            }.getOrNull()
        val reason =
            when {
                id.isBlank() -> NO_IDENTIFIER
                record?.toMemory(context) == null || record.title.isBlank() -> UNREADABLE_RECORD
                record.title.length > MEMORY_TITLE_LIMIT || record.note.orEmpty().length > MEMORY_NOTE_LIMIT -> TOO_LONG
                else -> null
            }
        return record.unless(reason)
    }

    fun health(row: Map<String, String>): HealthRow? {
        if (row.isEmpty()) return null.unless(UNREADABLE_RECORD)
        val id = row.getValue(RECORD_ID)
        val data = json(row)
        val record =
            runCatching {
                HealthRow(
                    id = idHere(id),
                    familyId = context.familyId,
                    childId = context.childId,
                    kind = data.text(HEALTH_KIND),
                    name = data.text(HEALTH_NAME),
                    note = data.optional(HEALTH_NOTE),
                    cream = data.optional(HEALTH_CREAM),
                    creamWhen = data.optional(HEALTH_CREAM_WHEN),
                    audience = data.text(HEALTH_AUDIENCE),
                    endedOn = data.optional(HEALTH_ENDED).ifEmpty { null },
                    authorId = context.authorId,
                    importId = importId,
                )
            }.getOrNull()
        val reason =
            when {
                id.isBlank() -> NO_IDENTIFIER
                record?.canBeSaved() != true -> UNREADABLE_RECORD
                else -> null
            }
        return record.unless(reason)
    }

    /**
     * A record the family still has keeps its id, so it is recognised and left alone. Any other gets a new
     * one: the server never takes back the id of a deleted record, and in another family the old id may
     * still be in use.
     */
    private fun idHere(id: String) = if (id in known) id else recordId(context.familyId, id)

    private fun <T> T.unless(reason: String?): T? {
        reason?.let(leftOut::add)
        return takeIf { reason == null }
    }
}

/** The rows by column name; one that lost or gained a cell is empty, as its cells cannot be told apart. */
private fun table(
    csv: String,
    needed: Set<String>,
): List<Map<String, String>> {
    val rows = parseCsv(csv)
    val header = rows.firstOrNull().orEmpty()
    require(header.containsAll(needed)) { "Not a saved copy; it needs the columns $needed" }
    return rows
        .drop(1)
        .filterNot { it.all(String::isEmpty) }
        .map { if (it.size == header.size) header.zip(it.map(::unguarded)).toMap() else emptyMap() }
}

private fun json(row: Map<String, String>): JsonObject =
    runCatching { Json.parseToJsonElement(row[DATA].orEmpty()).jsonObject }.getOrNull() ?: JsonObject(emptyMap())

private fun photoNames(memory: JsonObject): JsonArray? = runCatching { memory[MEMORY_PHOTOS]?.jsonArray }.getOrNull()
