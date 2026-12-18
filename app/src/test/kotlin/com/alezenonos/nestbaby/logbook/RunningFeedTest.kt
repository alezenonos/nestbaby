package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class RunningFeedTest {
    private val start = LocalDateTime.of(2026, 12, 18, 15, 52)

    // Each logged side gets a fresh id; these tests are about times, sides and minutes.
    private fun List<Entry.Breastfeed>.withoutIds() = map { it.copy(id = "") }

    @Test
    fun `finishing a feed logs a breastfeed from its start`() {
        val entries = RunningFeed(start, Side.LEFT).finish(start.plusMinutes(14))
        assertEquals(listOf(Entry.Breastfeed(start, "You", Side.LEFT, 14, id = "")), entries.withoutIds())
    }

    @Test
    fun `a part minute counts as a whole one`() {
        assertEquals(13, RunningFeed(start, Side.RIGHT).finish(start.plusSeconds(754)).single().minutes)
    }

    @Test
    fun `a feed stopped at once still lasts a minute`() {
        assertEquals(1, RunningFeed(start, Side.RIGHT).finish(start).single().minutes)
    }

    @Test
    fun `switching side logs each side on its own`() {
        val switched = start.plusMinutes(10)
        val entries =
            RunningFeed(start, Side.LEFT)
                .switchTo(Side.RIGHT, switched)
                .finish(switched.plusMinutes(5))
        assertEquals(
            listOf(
                Entry.Breastfeed(start, "You", Side.LEFT, 10, id = ""),
                Entry.Breastfeed(switched, "You", Side.RIGHT, 5, id = ""),
            ),
            entries.withoutIds(),
        )
    }

    @Test
    fun `the timer counts from the first side's start`() {
        val feed = RunningFeed(start, Side.LEFT).switchTo(Side.RIGHT, start.plusMinutes(10))
        assertEquals(start, feed.began)
        assertEquals(Side.RIGHT, feed.side)
    }

    @Test
    fun `picking the side already running changes nothing`() {
        val feed = RunningFeed(start, Side.LEFT)
        assertEquals(feed, feed.switchTo(Side.LEFT, start.plusMinutes(3)))
    }
}
