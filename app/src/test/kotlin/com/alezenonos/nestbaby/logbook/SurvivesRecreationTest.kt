package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.LocalDateTime

/** Android keeps screen state across rotation by serialising it, so the log must survive that. */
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
    fun `the log counts the same after it survived, counted before or not`() {
        val left = Entry.Breastfeed(now, "Sam", Side.LEFT, 5, ended = now.plusMinutes(5))
        val right = Entry.Breastfeed(now.plusMinutes(5), "Sam", Side.RIGHT, 5, ended = now.plusMinutes(10))
        val book = Logbook(listOf(left, right))
        assertEquals(1, roundTrip(book).summary(now.toLocalDate()).feeds)
        assertEquals(1, book.summary(now.toLocalDate()).feeds)
        assertEquals(1, roundTrip(book).summary(now.toLocalDate()).feeds)
    }

    @Test
    fun `a meal survives with how each food went down`() {
        val meal = Entry.Solids(now, "Sam", "Egg", marks = listOf(FoodMark("Egg", Taste.OK, "Red cheeks")))
        assertEquals(meal, roundTrip(meal))
    }

    @Test
    fun `a changed entry keeps its id and who changed it`() {
        val entry = Entry.Nappy(now, "Sam", NappyKind.WET, rash = false).changed(by = "You")
        val back = roundTrip(entry)
        assertEquals(entry.id, back.id)
        assertEquals("You", back.changedBy)
    }
}
