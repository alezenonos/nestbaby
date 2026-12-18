package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.LocalDateTime

/** Android keeps screen state across rotation by serialising it, so the log and a running feed must survive that. */
class SurvivesRecreationTest {
    private val now = LocalDateTime.of(2026, 12, 18, 16, 5)

    private fun <T> roundTrip(value: T): T {
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).use { out -> out.writeObject(value) } }
        @Suppress("UNCHECKED_CAST")
        return ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use { it.readObject() as T }
    }

    @Test
    fun `the log survives with every entry`() {
        val book = sampleLogbook(now)
        assertEquals(book.entries, roundTrip(book).entries)
    }

    @Test
    fun `a running feed survives with its earlier side`() {
        val feed = RunningFeed(now, Side.LEFT).switchTo(Side.RIGHT, now.plusMinutes(10))
        assertEquals(feed, roundTrip(feed))
    }

    @Test
    fun `a changed entry keeps its id and who changed it`() {
        val entry = Entry.Nappy(now, "Sam", NappyKind.WET, rash = false).changed(by = "You")
        val back = roundTrip(entry)
        assertEquals(entry.id, back.id)
        assertEquals("You", back.changedBy)
    }
}
