package com.alezenonos.nestbaby.importing

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads the CSV data export of the Nara Baby app.
 *
 * Each row becomes an entry, a memory, the baby profile, a row set aside for a later feature, or a
 * skipped row with its reason; one unreadable row never stops the rest. Photos are referred to by file
 * name only, as the export holds no image data (see [ImportResult.matchPhotos]).
 *
 * @throws IllegalArgumentException if [csv] is not this export.
 */
fun readNaraExport(csv: String): ImportResult {
    val rows = parseCsv(csv)
    val header = rows.firstOrNull().orEmpty()
    val missing = REQUIRED_COLUMNS - header.toSet()
    require(missing.isEmpty()) { "Not a Nara Baby export; missing columns $missing" }

    var child: ImportedChild? = null
    val entries = mutableListOf<ImportedEntry>()
    val memories = mutableListOf<ImportedMemory>()
    val setAside = mutableListOf<SetAsideRow>()
    val skipped = mutableListOf<SkippedRow>()
    val babies = mutableSetOf<String>()

    for (values in rows.drop(1)) {
        if (values.all { it.isEmpty() }) continue
        val row = Row(header.zip(values).toMap())
        row["_profileKey"]?.let(babies::add)
        try {
            when (val type = row.required("Type")) {
                "Profile" -> child = row.toChild()
                "Baby First" -> memories += row.toMemory(row.required("[Baby First] Baby First"))
                "Milestone" -> memories += row.toMemory(row.required("[Milestone] Milestone"))
                in SET_ASIDE_TYPES -> setAside += SetAsideRow(row.id, type, row.fields.filterValues { it.isNotEmpty() })
                else -> entries += row.toEntry(row.details(type))
            }
        } catch (e: UnreadableRow) {
            skipped += SkippedRow(row.id, e.reason)
        }
    }
    return ImportResult(child, entries, memories, setAside, skipped, babies.size)
}

private val REQUIRED_COLUMNS =
    setOf("Type", "Start Date/time (Epoch)", "Time Zone", "Created By Caregiver", "_activityKey")

/** Kinds nestbaby will track later; their rows are kept whole. */
private val SET_ASIDE_TYPES = setOf("Sleep")

/** A row that cannot be imported; [reason] is shown to the parent. */
internal class UnreadableRow(
    val reason: String,
    cause: Throwable? = null,
) : Exception(reason, cause)

/** One export row, by column name, with readers that turn bad values into [UnreadableRow]. */
internal class Row(
    val fields: Map<String, String>,
) {
    val id = fields["_activityKey"].orEmpty()

    val occurredAt: Instant
        get() =
            required("Start Date/time (Epoch)").toLongOrNull()?.let(Instant::ofEpochMilli)
                ?: throw UnreadableRow("unreadable time")

    val timeZone: ZoneId
        get() =
            try {
                ZoneId.of(required("Time Zone"))
            } catch (e: DateTimeException) {
                throw UnreadableRow("unknown time zone ${this["Time Zone"]}", e)
            }

    operator fun get(column: String): String? = fields[column]?.takeIf { it.isNotEmpty() }

    fun required(column: String): String = this[column] ?: throw UnreadableRow("missing $column")

    fun lines(column: String): List<String> = required(column).nonBlankLines()

    fun number(value: String): Double {
        val number = value.toDoubleOrNull()?.takeIf { it.isFinite() }
        return number ?: throw UnreadableRow("unreadable number $value")
    }

    inline fun <reified T : Enum<T>> enumOf(
        value: String,
        what: String,
    ): T = enumValues<T>().firstOrNull { it.name == value } ?: throw UnreadableRow("unknown $what $value")
}

internal fun String.nonBlankLines(): List<String> = lines().map { it.trim() }.filter { it.isNotEmpty() }

private fun Row.toEntry(details: EntryDetails) =
    ImportedEntry(id, occurredAt, timeZone, required("Created By Caregiver"), this["Note"], this["Photo"], details)

private fun Row.toMemory(title: String) =
    ImportedMemory(
        id,
        title,
        occurredAt.atZone(timeZone).toLocalDate(),
        required("Created By Caregiver"),
        this["Note"],
        this["Photo"],
    )

private fun Row.toChild(): ImportedChild {
    val birthDate =
        this["[Profile] Birth Date"]?.let {
            try {
                LocalDate.parse(it)
            } catch (e: DateTimeException) {
                throw UnreadableRow("unreadable birth date", e)
            }
        }
    return ImportedChild(required("Profile Name"), birthDate, this["[Profile] Sex"])
}
