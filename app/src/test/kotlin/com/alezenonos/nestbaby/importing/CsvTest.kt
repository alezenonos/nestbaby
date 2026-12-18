package com.alezenonos.nestbaby.importing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CsvTest {
    @Test
    fun `splits plain fields and rows`() {
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d")), parseCsv("a,b\nc,d\n"))
    }

    @Test
    fun `keeps commas, doubled quotes and line breaks inside quoted fields`() {
        val text =
            """
            'x, y','say ''hi''','Bread
            Lentils'
            """.trimIndent().replace('\'', '"') + "\r\n"
        assertEquals(listOf(listOf("x, y", "say \"hi\"", "Bread\nLentils")), parseCsv(text))
    }

    @Test
    fun `reads empty fields as empty strings`() {
        assertEquals(listOf(listOf("a", "", "", "b")), parseCsv("a,,\"\",b"))
    }

    @Test
    fun `ignores a leading byte order mark`() {
        assertEquals(listOf(listOf("Type")), parseCsv("\uFEFFType\n"))
    }

    @Test
    fun `rejects a quoted field that never closes`() {
        assertThrows<IllegalArgumentException> { parseCsv("\"open,b\n") }
    }
}
