package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDateTime

// Expected values come from the design (docs/superpowers/specs/2026-12-19-memories-and-shared-timer-design.md,
// "Shared feed timer") and from clock arithmetic done by hand.
class FeedTimerTest {
    private val start = LocalDateTime.of(2026, 12, 19, 15, 52)
    private val store = InMemoryEntryStore(Logbook(emptyList()))
    private val timer = FeedTimer(store)

    private fun began(side: Entry.Breastfeed) = store.book.value.let { it.firstSide(side).at }

    private fun entries() = store.book.value.entries

    private fun only() = entries().single() as Entry.Breastfeed

    @Test
    fun `starting saves a breastfeed on that side from now with no end`() {
        timer.start(Side.LEFT, start)
        val feed = only()
        assertEquals(start, feed.at)
        assertEquals(Side.LEFT, feed.side)
        assertEquals(YOU, feed.by)
        assertNull(feed.minutes)
        assertNull(feed.ended)
        assertTrue(feed.running)
        assertEquals("in progress", feed.detail)
    }

    @Test
    fun `a start drops the seconds' fraction so a side's end and the next side's start match exactly`() {
        timer.start(Side.LEFT, start.plusSeconds(5).plusNanos(123_456_789))
        assertEquals(start.plusSeconds(5), only().at)
    }

    @Test
    fun `a guest's timer leaves a feed someone else is timing alone and starts its own`() {
        val theirs = Entry.Breastfeed(start, "Family", Side.LEFT, null)
        store.add(theirs)
        val guest = FeedTimer(store, ownOnly = true)
        assertNull(guest.current(store.book.value, null))
        assertNull(guest.current(store.book.value, theirs.id))
        val mine = guest.start(Side.RIGHT, start.plusMinutes(1))
        assertEquals(YOU, mine.by)
        assertEquals(2, entries().size)
        assertTrue((store.book.value.find(theirs.id) as Entry.Breastfeed).running)
    }

    @Test
    fun `a parent's timer opens a feed someone else is timing`() {
        val theirs = Entry.Breastfeed(start, "Sam", Side.LEFT, null)
        store.add(theirs)
        assertEquals(theirs, timer.current(store.book.value, null))
    }

    @Test
    fun `starting while a feed is open opens that feed instead of starting another`() {
        val first = timer.start(Side.LEFT, start)
        val again = timer.start(Side.RIGHT, start.plusMinutes(2))
        assertEquals(first, again)
        assertEquals(listOf(first), entries())
    }

    @Test
    fun `stopping gives the open side its end and its minutes, a part minute counting as whole`() {
        val open = timer.start(Side.RIGHT, start)
        timer.stop(open, start.plusSeconds(754))
        val feed = only()
        assertEquals(13, feed.minutes)
        assertEquals(start.plusSeconds(754), feed.ended)
        assertFalse(feed.running)
        assertEquals("13 min", feed.detail)
    }

    @Test
    fun `a feed stopped at once still lasts a minute`() {
        val open = timer.start(Side.RIGHT, start)
        timer.stop(open, start)
        assertEquals(1, only().minutes)
    }

    @Test
    fun `switching closes the open side and opens the other side from the same moment`() {
        val open = timer.start(Side.LEFT, start)
        val switched = start.plusMinutes(10)
        val right = timer.switch(open, Side.RIGHT, switched)
        val (newest, oldest) = entries().map { it as Entry.Breastfeed }
        assertEquals(right, newest)
        assertEquals(Side.RIGHT, newest.side)
        assertEquals(switched, newest.at)
        assertTrue(newest.running)
        assertEquals(open.id, oldest.id)
        assertEquals(10, oldest.minutes)
        assertEquals(switched, oldest.ended)
    }

    @Test
    fun `switching to the side already open changes nothing`() {
        val open = timer.start(Side.LEFT, start)
        assertSame(open, timer.switch(open, Side.LEFT, start.plusMinutes(3)))
        assertEquals(listOf(open), entries())
    }

    @Test
    fun `discarding deletes the open side and keeps the sides already finished`() {
        val left = timer.start(Side.LEFT, start)
        val right = timer.switch(left, Side.RIGHT, start.plusMinutes(10))
        timer.discard(right)
        assertEquals(listOf(left.id), entries().map { it.id })
        assertEquals(10, only().minutes)
    }

    @Test
    fun `open feeds are the breastfeeds with no minutes yet, newest first, two at once included`() {
        val book =
            Logbook(
                listOf(
                    Entry.Breastfeed(start, "Sam", Side.LEFT, null, id = "sam"),
                    Entry.Breastfeed(start.plusMinutes(1), YOU, Side.RIGHT, null, id = "mine"),
                    Entry.Breastfeed(start.minusHours(3), YOU, Side.RIGHT, 12, id = "done"),
                    Entry.Bottle(start.plusMinutes(2), YOU, 90, Milk.FORMULA, id = "bottle"),
                ),
            )
        assertEquals(listOf("mine", "sam"), book.openFeeds().map { it.id })
    }

    @Test
    fun `the clock counts from the first side of the feed`() {
        val left = timer.start(Side.LEFT, start)
        val right = timer.switch(left, Side.RIGHT, start.plusMinutes(10))
        val third = timer.switch(right, Side.LEFT, start.plusMinutes(25))
        assertEquals(start, began(third))
    }

    @Test
    fun `a breastfeed logged by hand that ended as this one began is not part of it`() {
        val byHand = Entry.Breastfeed(start.minusMinutes(10), YOU, Side.LEFT, 10)
        store.add(byHand)
        val open = timer.start(Side.RIGHT, start)
        assertEquals(start, began(open))
    }

    @Test
    fun `switching in the same second as the start still finds where the feed began`() {
        // Review finding: a side that ends the moment it starts must not count as its own earlier side.
        val left = timer.start(Side.LEFT, start)
        val right = timer.switch(left, Side.RIGHT, start)
        assertEquals(start, began(right))
    }

    @Test
    fun `another parent's feed that ended as this one began is not part of it`() {
        store.add(Entry.Breastfeed(start.minusMinutes(13), "Sam", Side.LEFT, 13, ended = start))
        val open = timer.start(Side.RIGHT, start)
        assertEquals(start, began(open))
    }

    @Test
    fun `a side on the same breast that ended as this one began is another feed`() {
        store.add(Entry.Breastfeed(start.minusMinutes(13), YOU, Side.RIGHT, 13, ended = start))
        val open = timer.start(Side.RIGHT, start)
        assertEquals(start, began(open))
    }

    @Test
    fun `a stop on a phone whose clock is behind never ends a side before it started`() {
        val open = timer.start(Side.LEFT, start)
        timer.stop(open, start.minusMinutes(2))
        assertEquals(start, only().ended)
        assertEquals(1, only().minutes)
    }

    /** A store that saves later, as the phone's database does: its book shows a change only on [catchUp]. */
    private class SlowStore : EntryStore {
        private val saved = InMemoryEntryStore(Logbook(emptyList()))
        private val waiting = mutableListOf<(EntryStore) -> Unit>()
        override val book = saved.book

        override fun add(entry: Entry) {
            waiting += { it.add(entry) }
        }

        override fun update(
            entry: Entry,
            by: String,
            original: Entry?,
        ) {
            waiting += { it.update(entry, by, original) }
        }

        override fun switchSide(
            ended: Entry.Breastfeed,
            by: String,
            original: Entry.Breastfeed,
            next: Entry.Breastfeed,
        ) {
            waiting += { it.switchSide(ended, by, original, next) }
        }

        override fun delete(id: String) {
            waiting += { it.delete(id) }
        }

        fun catchUp() {
            waiting.forEach { it(saved) }
            waiting.clear()
        }
    }

    @Test
    fun `a second tap on start before the save shows reopens the feed just started`() {
        val slow = SlowStore()
        val timer = FeedTimer(slow)
        val first = timer.start(Side.LEFT, start)
        assertEquals(first, timer.start(Side.LEFT, start.plusSeconds(1)))
        assertEquals(first, timer.current(slow.book.value, null))
        slow.catchUp()
        assertEquals(listOf(first), slow.book.value.entries)
    }

    @Test
    fun `after a switch the timer shows the new side even before the save shows`() {
        val slow = SlowStore()
        val timer = FeedTimer(slow)
        val left = timer.start(Side.LEFT, start)
        slow.catchUp()
        val right = timer.switch(left, Side.RIGHT, start.plusMinutes(5))
        assertEquals(right, timer.current(slow.book.value, right.id))
        slow.catchUp()
        assertEquals(right, timer.current(slow.book.value, right.id))
    }

    // Issue 139: the timer's own side stands in only until the book has shown it once.
    @Test
    fun `a feed started here that the other parent deletes is gone, and a new one is saved`() {
        val mine = timer.start(Side.LEFT, start)
        timer.seen(store.book.value)
        store.delete(mine.id)
        assertNull(timer.current(store.book.value, mine.id))
        val next = timer.start(Side.RIGHT, start.plusMinutes(20))
        assertEquals(listOf(next), entries())
    }

    @Test
    fun `a book without the side just started does not end its stand-in`() {
        val slow = SlowStore()
        val timer = FeedTimer(slow)
        val first = timer.start(Side.LEFT, start)
        timer.seen(slow.book.value)
        assertEquals(first, timer.current(slow.book.value, null))
    }

    @Test
    fun `each side started here stands in until it is shown itself`() {
        val slow = SlowStore()
        val timer = FeedTimer(slow)
        val left = timer.start(Side.LEFT, start)
        slow.catchUp()
        timer.seen(slow.book.value)
        val right = timer.switch(left, Side.RIGHT, start.plusMinutes(5))
        assertEquals(right, timer.current(slow.book.value, right.id))
    }

    @Test
    fun `a side already stopped is not stopped again by a second tap`() {
        val slow = SlowStore()
        val timer = FeedTimer(slow)
        val open = timer.start(Side.LEFT, start)
        slow.catchUp()
        timer.stop(open, start.plusMinutes(5))
        timer.stop(open, start.plusMinutes(6))
        slow.catchUp()
        assertEquals(
            5,
            (
                slow.book.value.entries
                    .single() as Entry.Breastfeed
            ).minutes,
        )
        assertNull(timer.current(slow.book.value, open.id))
    }

    @Test
    fun `after discarding a feed started here a new one can start`() {
        // Review finding: the discarded side must not come back as the side "just started".
        val discarded = timer.start(Side.LEFT, start)
        timer.discard(discarded)
        assertNull(timer.current(store.book.value, null))
        val next = timer.start(Side.RIGHT, start.plusMinutes(1))
        assertEquals(listOf(next), entries())
    }

    @Test
    fun `a second tap on switch before the save shows opens only one new side`() {
        val slow = SlowStore()
        val timer = FeedTimer(slow)
        val left = timer.start(Side.LEFT, start)
        slow.catchUp()
        val right = timer.switch(left, Side.RIGHT, start.plusMinutes(5))
        assertEquals(right, timer.switch(left, Side.RIGHT, start.plusMinutes(5).plusSeconds(1)))
        slow.catchUp()
        assertEquals(
            listOf(right.id),
            slow.book.value
                .openFeeds()
                .map { it.id },
        )
    }

    // Issue 188: the other parent ended or deleted the feed a moment before the tap.
    @Test
    fun `C4 switching a side the other parent just deleted leaves nothing running`() {
        val left = timer.start(Side.LEFT, start)
        timer.seen(store.book.value)
        store.delete(left.id)
        val right = timer.switch(left, Side.RIGHT, start.plusMinutes(5))
        assertEquals(emptyList<Entry>(), entries())
        assertNull(timer.current(store.book.value, right.id))
    }

    @Test
    fun `C4 switching a side the other parent just ended leaves nothing running`() {
        val left = Entry.Breastfeed(start, "Sam", Side.LEFT, null).also(store::add)
        store.update(left.copy(minutes = 4, ended = start.plusMinutes(4)), by = "Sam")
        val right = timer.switch(left, Side.RIGHT, start.plusMinutes(5))
        assertEquals(4, only().minutes)
        assertNull(timer.current(store.book.value, right.id))
    }

    @Test
    fun `a switch before the first side shows keeps the new side on the screen`() {
        val slow = SlowStore()
        val timer = FeedTimer(slow)
        val left = timer.start(Side.LEFT, start)
        val right = timer.switch(left, Side.RIGHT, start.plusMinutes(5))
        timer.seen(slow.book.value)
        assertEquals(right, timer.current(slow.book.value, right.id))
        slow.catchUp()
        assertEquals(right, timer.current(slow.book.value, right.id))
        val open = slow.book.value.openFeeds()
        assertEquals(listOf(right.id), open.map { it.id })
    }

    @Test
    fun `when the other parent switches side the clock still counts from the first side`() {
        val mine = timer.start(Side.LEFT, start)
        val samsSide = FeedTimer(store, by = "Sam").switch(mine, Side.RIGHT, start.plusMinutes(10))
        assertEquals(start, began(samsSide))
    }

    @Test
    fun `the timer shows the side asked for while it runs, otherwise any open feed`() {
        val mine = timer.start(Side.LEFT, start)
        store.add(Entry.Breastfeed(start.plusMinutes(1), "Sam", Side.RIGHT, null, id = "sam"))
        val book = store.book.value
        assertEquals(mine, timer.current(book, mine.id))
        assertEquals("sam", timer.current(book, null)?.id)
        assertEquals("sam", timer.current(book, "gone")?.id)
    }

    @Test
    fun `editing a timed side's start or minutes moves its end to match`() {
        val timed = Entry.Breastfeed(start, YOU, Side.LEFT, 13, ended = start.plusSeconds(754))
        val later = start.plusMinutes(30)
        assertEquals(later.plusMinutes(13), Logbook(listOf(timed)).edited(timed, later, Side.LEFT, 13).ended)
        assertEquals(start.plusMinutes(20), Logbook(listOf(timed)).edited(timed, start, Side.LEFT, 20).ended)
        assertEquals(start.plusSeconds(754), Logbook(listOf(timed)).edited(timed, start, Side.RIGHT, 13).ended)
    }

    @Test
    fun `setting the end of a running side gives it minutes and an end, and a side logged by hand gets none`() {
        val running = Entry.Breastfeed(start, YOU, Side.LEFT, null)
        val set = Logbook(listOf(running)).edited(running, start, Side.LEFT, 25)
        assertEquals(25, set.minutes)
        assertEquals(start.plusMinutes(25), set.ended)
        val byHand = Entry.Breastfeed(start, YOU, Side.LEFT, 10)
        assertNull(Logbook(listOf(byHand)).edited(byHand, start.plusMinutes(5), Side.RIGHT, 12).ended)
    }

    @Test
    fun `still feeding is asked once the feed has run an hour`() {
        assertFalse(askStillFeeding(Duration.ofMinutes(59).plusSeconds(59)))
        assertTrue(askStillFeeding(Duration.ofHours(1)))
        assertTrue(askStillFeeding(Duration.ofHours(3)))
    }

    @Test
    fun `minutes between two times round a part minute up and are at least one`() {
        assertEquals(1, minutesIn(Duration.between(start, start)))
        assertEquals(1, minutesIn(Duration.between(start, start.plusSeconds(1))))
        assertEquals(1, minutesIn(Duration.between(start, start.plusSeconds(60))))
        assertEquals(2, minutesIn(Duration.between(start, start.plusSeconds(61))))
        assertEquals(14, minutesIn(Duration.between(start, start.plusMinutes(14))))
    }
}
