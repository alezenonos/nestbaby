package com.alezenonos.nestbaby.importing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.time.ZoneId

class ImportTextTest {
    private val nicosia = ZoneId.of("Asia/Nicosia")

    // 23:30 UTC on the 21st is 01:30 on the 22nd in Nicosia.
    private val batch = ImportBatch("i", "f", "u", "2026-12-21T23:30:00Z", records = 5105)

    @Test
    fun `counts read as a person writes them`() {
        assertEquals("5,105 records", recordsText(5105))
        assertEquals("1 record", recordsText(1))
        assertEquals("0 records", recordsText(0))
    }

    @Test
    fun `an import is named by its day on the phone's clock`() {
        assertEquals("Brought in on 22-12-2026", importTitle(batch, nicosia))
        // As the server writes it.
        assertEquals("Brought in on 21-12-2026", importTitle(batch.copy(createdAt = "2026-12-21 10:00:00.5Z"), nicosia))
        assertEquals("Brought in earlier", importTitle(batch.copy(createdAt = ""), nicosia))
    }

    @Test
    fun `a photo chosen as the file points to the photo folder while photos are missing`() {
        val pointer = "That's a photo. To add photos to your memories, tap “Choose the photo folder” further down."
        assertEquals(pointer, messageText(A_PHOTO, photosMissing = true))
        assertEquals(A_PHOTO, messageText(A_PHOTO, photosMissing = false))
        assertEquals(NOT_AN_EXPORT, messageText(NOT_AN_EXPORT, photosMissing = true))
        assertEquals(null, messageText(null, photosMissing = true))
    }

    @Test
    fun `an undone import says its records are hidden`() {
        assertEquals("5,105 records", importDetail(batch))
        assertEquals("Undone: 5,105 records hidden", importDetail(batch.copy(undoneAt = "2026-12-22T08:00:00Z")))
    }

    @Test
    fun `the save button says what it will do`() {
        assertEquals("Bring in 2 records", saveLabel(fresh = 2, comingBack = 0))
        assertEquals("Bring back 3 records", saveLabel(fresh = 0, comingBack = 3))
        assertEquals("Bring in 2 and bring back 3 records", saveLabel(fresh = 2, comingBack = 3))
        assertEquals("Nothing new to bring in", saveLabel(fresh = 0, comingBack = 0))
    }

    // Issue 138: an undone import comes back whole, so the parent is told when that is more than the file has.
    @Test
    fun `what comes back is told in full`() {
        assertEquals("1 record from an import you undid will show again.", comingBackText(1, notInFile = 0))
        assertEquals(
            "210 records from an import you undid will show again: all of it, not only the records in this file.",
            comingBackText(210, notInFile = 209),
        )
    }

    @Test
    fun `the end says what was done`() {
        assertEquals("2 records brought in", doneText(ImportStep.Done(2, 0)))
        assertEquals("3 records are back", doneText(ImportStep.Done(0, 3)))
        assertEquals("1 record is back", doneText(ImportStep.Done(0, 1)))
        assertEquals("2 records brought in, 3 records are back", doneText(ImportStep.Done(2, 3)))
        assertEquals("Everything in this file is already here", doneText(ImportStep.Done(0, 0)))
    }

    @Test
    fun `a file is read as UTF-8`() {
        assertEquals("Μωρό", readFile(ByteArrayInputStream("Μωρό".toByteArray()), limit = 100))
    }

    @Test
    fun `a pause while the file arrives is not its end`() {
        val pausing =
            object : ByteArrayInputStream("12345".toByteArray()) {
                private var paused = false

                override fun read(buffer: ByteArray): Int = if (paused) super.read(buffer) else 0.also { paused = true }
            }
        assertEquals("12345", readFile(pausing, limit = 5))
    }

    @Test
    fun `a file over the limit is refused, one at the limit is read`() {
        assertEquals("12345", readFile(ByteArrayInputStream("12345".toByteArray()), limit = 5))
        assertThrows(IOException::class.java) { readFile(ByteArrayInputStream("123456".toByteArray()), limit = 5) }
    }
}
