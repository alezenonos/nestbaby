package com.alezenonos.nestbaby.importing

/**
 * Splits CSV [text] into rows of fields, following RFC 4180: quoted fields may hold commas, line
 * breaks and doubled quotes. A leading byte order mark is ignored.
 *
 * @throws IllegalArgumentException if a quoted field is never closed.
 */
fun parseCsv(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var i = if (text.startsWith('\uFEFF')) 1 else 0

    fun endField() {
        row.add(field.toString())
        field.clear()
    }

    fun endRow() {
        endField()
        rows.add(row)
        row = mutableListOf()
    }

    while (i < text.length) {
        val c = text[i]
        when {
            quoted && c == '"' && text.getOrNull(i + 1) == '"' -> {
                field.append('"')
                i++
            }
            quoted && c == '"' -> quoted = false
            quoted -> field.append(c)
            c == '"' -> quoted = true
            c == ',' -> endField()
            c == '\r' && text.getOrNull(i + 1) == '\n' -> {
                endRow()
                i++
            }
            c == '\n' -> endRow()
            else -> field.append(c)
        }
        i++
    }
    require(!quoted) { "A quoted field is never closed" }
    if (field.isNotEmpty() || row.isNotEmpty()) endRow()
    return rows
}
