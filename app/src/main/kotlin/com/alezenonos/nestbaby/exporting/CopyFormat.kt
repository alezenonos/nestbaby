package com.alezenonos.nestbaby.exporting

// The names inside a saved copy, shared by the writer here and the reader in `importing`. Copies already
// saved keep these names, so changing one would make them unreadable.

internal const val ENTRIES_FILE = "entries.csv"
internal const val MEMORIES_FILE = "memories.csv"
internal const val HEALTH_FILE = "health.csv"
internal const val READ_ME_FILE = "read-me.txt"
internal const val PHOTOS_FOLDER = "photos"

internal const val LOGGED_BY = "Logged by"
internal const val BABY = "Baby"
internal const val RECORD_ID = "Record id"
internal const val RECORD_TYPE = "Record type"
internal const val MOMENT = "Moment"
internal const val ENDED = "Ended"
internal const val TIME_ZONE = "Time zone"
internal const val DATA = "Data"

/** The fields in a memory's [DATA]. */
internal const val MEMORY_TITLE = "title"
internal const val MEMORY_DATE = "date"
internal const val MEMORY_NOTE = "note"
internal const val MEMORY_PHOTOS = "photo_names"
internal const val MEMORY_FESTIVE = "festive"

/** The fields in the [DATA] of an allergy or condition. */
internal const val HEALTH_KIND = "kind"
internal const val HEALTH_NAME = "name"
internal const val HEALTH_NOTE = "note"
internal const val HEALTH_CREAM = "cream"
internal const val HEALTH_CREAM_WHEN = "cream_when"
internal const val HEALTH_AUDIENCE = "audience"
internal const val HEALTH_ENDED = "ended_on"

private const val QUOTE = "\""

/** What a spreadsheet takes as the start of a formula (OWASP, CSV injection). */
private const val FORMULA_STARTS = "=+-@\t\r"

/**
 * [rows] as CSV text that spreadsheets open as it is: marked as UTF-8, every cell quoted, and an
 * apostrophe before anything that would run as a formula.
 */
internal fun csvText(rows: List<List<String>>): String =
    rows.joinToString(separator = "", prefix = "\uFEFF") { row ->
        row.joinToString(",", postfix = "\r\n", transform = ::cell)
    }

/** The text of a [cell] as it was before [csvText] guarded it. */
internal fun unguarded(cell: String): String =
    if (cell.startsWith("'") && cell.drop(1).firstOrNull() in FORMULA_STARTS.toSet()) cell.drop(1) else cell

private fun cell(text: String): String {
    val safe = if (text.isNotEmpty() && text[0] in FORMULA_STARTS) "'$text" else text
    return QUOTE + safe.replace(QUOTE, QUOTE + QUOTE) + QUOTE
}
