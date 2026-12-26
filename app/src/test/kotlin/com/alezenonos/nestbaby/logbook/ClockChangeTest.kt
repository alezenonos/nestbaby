package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

/** A feed over the clock change of Cyprus, at 01:00 UTC: ten minutes are ten minutes, whatever the clock says. */
class ClockChangeTest {
    private val zone = ZoneId.of("Asia/Nicosia")
    private val before = TimeZone.getDefault()

    @BeforeEach
    fun onAPhoneInCyprus() = TimeZone.setDefault(TimeZone.getTimeZone(zone))

    @AfterEach
    fun back() = TimeZone.setDefault(before)

    private fun clock(moment: Instant) = LocalDateTime.ofInstant(moment, zone)

    private fun sideAt(began: Instant) = Entry.Breastfeed(clock(began), YOU, Side.LEFT, null, id = "left")

    private fun bookOf(began: Instant) = Logbook(listOf(sideAt(began)), mapOf("left" to began))

    @ParameterizedTest(name = "C3 a feed from 00:55 to 01:05 UTC on {0} is ten minutes")
    @ValueSource(strings = ["2026-03-29", "2026-10-25"])
    fun `C3 a feed over the clock change is as long as it took`(day: String) {
        val began = Instant.parse("${day}T00:55:00Z")
        val end = clock(Instant.parse("${day}T01:05:00Z"))
        val feed = sideAt(began)

        val stopped = InMemoryEntryStore(bookOf(began))
        FeedTimer(stopped).stop(feed, end)
        assertEquals(feed.copy(minutes = 10, changedBy = YOU, ended = end), stopped.book.value.find("left"))

        val switched = InMemoryEntryStore(bookOf(began))
        val right = FeedTimer(switched).switch(feed, Side.RIGHT, end)
        assertEquals(feed.copy(minutes = 10, changedBy = YOU, ended = end), switched.book.value.find("left"))
        assertEquals(end, right.at)

        val passed = bookOf(began).passed(feed, end)
        assertEquals(Duration.ofMinutes(10), passed)
        assertEquals("10 min", agoText(feed.at, end, passed))
        assertFalse(askStillFeeding(passed))
    }

    @Test
    fun `C3 a feed of over an hour that ends at the same clock time is not a feed of a moment`() {
        val began = Instant.parse("2026-10-25T00:20:00Z")
        val end = clock(Instant.parse("2026-10-25T01:20:00Z"))
        val store = InMemoryEntryStore(bookOf(began))
        assertEquals(sideAt(began).at, end)
        assertTrue(askStillFeeding(store.book.value.passed(sideAt(began), end)))
        FeedTimer(store).stop(sideAt(began), end)
        assertEquals(60, (store.book.value.find("left") as Entry.Breastfeed).minutes)
    }

    @Test
    fun `C3 a feed the book does not show yet is counted from the latest time its clock time has been`() {
        val began = clock(Instant.parse("2026-10-25T01:20:00Z"))
        val passed = Logbook(emptyList()).passed(Entry.Breastfeed(began, YOU, Side.LEFT, null), began.plusMinutes(5))
        assertEquals(Duration.ofMinutes(5), passed)
    }

    @ParameterizedTest(name = "C3 an end set to ten minutes on {0} is ten minutes after the start")
    @ValueSource(strings = ["2026-03-29", "2026-10-25"])
    fun `C3 setting the length of a feed ends it that long after it began`(day: String) {
        val began = Instant.parse("${day}T00:55:00Z")
        val set = bookOf(began).edited(sideAt(began), clock(began), Side.LEFT, 10)
        assertEquals(clock(Instant.parse("${day}T01:05:00Z")), set.ended)
    }

    @Test
    fun `C3 a start moved to before the clocks go forward keeps the length`() {
        val began = Instant.parse("2026-03-29T01:30:00Z")
        val moved = clock(Instant.parse("2026-03-29T00:50:00Z"))
        val set = bookOf(began).edited(sideAt(began), moved, Side.LEFT, 20)
        assertEquals(clock(Instant.parse("2026-03-29T01:10:00Z")), set.ended)
    }
}
