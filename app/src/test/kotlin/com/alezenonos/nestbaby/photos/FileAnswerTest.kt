package com.alezenonos.nestbaby.photos

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FileAnswerTest {
    @Test
    fun `a file that is there already counts as stored`() {
        assertEquals(FileAnswer.ALREADY_THERE, FileAnswer.of(400, "Duplicate The resource already exists"))
        assertEquals(FileAnswer.ALREADY_THERE, FileAnswer.of(409, "KeyAlreadyExists null"))
        assertEquals(FileAnswer.ALREADY_THERE, FileAnswer.of(409, ""))
    }

    @Test
    fun `a busy server or an old session is worth trying later`() {
        val later = listOf(401, 408, 429, 500, 503, 599)
        later.forEach { assertEquals(FileAnswer.TRY_LATER, FileAnswer.of(it, ""), "$it") }
    }

    @Test
    fun `anything else is a no`() {
        listOf(400, 403, 404, 499).forEach { assertEquals(FileAnswer.NO, FileAnswer.of(it, "not_found"), "$it") }
    }
}
