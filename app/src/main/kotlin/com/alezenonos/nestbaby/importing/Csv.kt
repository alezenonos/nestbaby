package com.alezenonos.nestbaby.importing

/**
 * Splits CSV [text] into rows of fields, following RFC 4180: quoted fields may hold commas, line
 * breaks and doubled quotes. A leading byte order mark is ignored.
 *
 * @throws IllegalArgumentException if a quoted field is never closed.
 */
fun parseCsv(text: String): List<List<String>> = CsvReader(text.removePrefix("\uFEFF")).readAll()

private class CsvReader(
    private val text: String,
) {
    private var pos = 0

    fun readAll(): List<List<String>> = buildList { while (pos < text.length) add(readRow()) }

    private fun readRow(): List<String> {
        val fields = buildList { do add(readField()) while (consume(',')) }
        consume('\r')
        consume('\n')
        return fields
    }

    private fun readField(): String = if (consume('"')) readQuoted() else readPlain()

    private fun readPlain(): String {
        val start = pos
        while (pos < text.length && text[pos] !in ",\r\n") pos++
        return text.substring(start, pos)
    }

    private fun readQuoted(): String =
        buildString {
            var closed = false
            while (!closed) {
                require(pos < text.length) { "A quoted field is never closed" }
                val c = text[pos++]
                when {
                    c != '"' -> append(c)
                    consume('"') -> append('"')
                    else -> closed = true
                }
            }
        }

    private fun consume(c: Char): Boolean {
        val matches = pos < text.length && text[pos] == c
        if (matches) pos++
        return matches
    }
}
