package com.alezenonos.nestbaby.logbook

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private const val SECONDS_PER_MINUTE = 60L

/** How long a feed runs before its card asks "Still feeding?". Decided by the human partner: one hour. */
val STILL_FEEDING_AFTER: Duration = Duration.ofHours(1)

/**
 * Times breastfeeds by saving them in [store] as they happen, so a feed being timed is on both parents'
 * phones and survives closing the app. Each side is its own breastfeed: open (no minutes) while it runs,
 * given its minutes and end when it stops. Times are kept to the second, so a side's end and the next
 * side's start are the same moment on every phone.
 *
 * @param ownOnly for a guest, who cannot change what someone else logged: the timer then works only
 * over feeds this member started and leaves the others running.
 */
class FeedTimer(
    private val store: EntryStore,
    private val by: String = YOU,
    private val ownOnly: Boolean = false,
) {
    // The store may show a change a moment after it is made, so a second tap must not act on the book alone:
    // the side this timer opened last, until the book has it, and the sides it stopped.
    private var opened: Entry.Breastfeed? = null
    private var openedShown = false

    // The side that one was switched from, and whether a book has shown it.
    private var before: String? = null
    private var beforeShown = false
    private val stopped = mutableSetOf<String>()

    /**
     * Takes note of each [book] the store shows. Once one has the side this timer opened, a later book
     * without it means someone deleted it.
     */
    fun seen(book: Logbook) {
        if (opened?.let { book.find(it.id) } != null) openedShown = true
        if (before?.let(book::find) != null) beforeShown = true
    }

    /** Starts a feed on [side] at [now], or, when one is open already, returns that one and starts nothing. */
    fun start(
        side: Side,
        now: LocalDateTime,
    ): Entry.Breastfeed {
        current(store.book.value, null)?.let { return it }
        return open(Entry.Breastfeed(now.withNano(0), by, side, null), after = null).also(store::add)
    }

    /**
     * The side the timer screen shows in [book]: the side asked for ([wanted]) while it runs; else the side
     * this timer just opened, before the book shows it; else any open feed. Null when none is open.
     */
    fun current(
        book: Logbook,
        wanted: String?,
    ): Entry.Breastfeed? {
        val open = book.openFeeds().filterNot { it.id in stopped || (ownOnly && it.by != by) }
        return open.firstOrNull { it.id == wanted }
            ?: opened?.takeIf { !openedShown && it.id !in stopped && book.find(it.id) == null && awaited(book) }
            ?: open.firstOrNull()
    }

    /**
     * Whether [book] may still show the side opened last. Not once the side it was switched from has ended or is gone
     * without it: the other parent ended or deleted that one first, and the switch was not saved.
     */
    private fun awaited(book: Logbook): Boolean {
        val from = before ?: return true
        return book.isRunning(from) || (!beforeShown && book.find(from) == null)
    }

    private fun open(
        side: Entry.Breastfeed,
        after: Entry.Breastfeed?,
    ): Entry.Breastfeed {
        before = after?.id
        // A side this timer did not just open itself came from a book.
        beforeShown = after?.id != opened?.id || openedShown
        opened = side
        openedShown = false
        return side
    }

    /** Ends [open] at [now] and opens [side] from the same moment; returns the side now open. */
    fun switch(
        open: Entry.Breastfeed,
        side: Side,
        now: LocalDateTime,
    ): Entry.Breastfeed {
        // A second tap on a side this timer already switched from returns the side that switch opened.
        return when {
            side == open.side -> open
            open.id in stopped -> opened?.takeIf { it.id !in stopped } ?: open
            else -> {
                val at = now.withNano(0)
                stopped += open.id
                open(Entry.Breastfeed(at, by, side, null), after = open)
                    .also { store.switchSide(ended(open, at), by, open, it) }
            }
        }
    }

    /**
     * Ends [open] at [end], or at its start if this phone's clock says earlier; a side already stopped here
     * is left as it is.
     */
    fun stop(
        open: Entry.Breastfeed,
        end: LocalDateTime,
    ) {
        if (!stopped.add(open.id)) return
        store.update(ended(open, end.withNano(0)), by = by, original = open)
    }

    // Never before it began, when this phone's clock is behind.
    private fun ended(
        open: Entry.Breastfeed,
        end: LocalDateTime,
    ): Entry.Breastfeed {
        val passed = store.book.value.passed(open, end)
        return open.copy(minutes = minutesIn(passed), ended = if (passed.isNegative) open.at else end)
    }

    /** Deletes [open]; sides of the same feed that already stopped stay. */
    fun discard(open: Entry.Breastfeed) {
        if (stopped.add(open.id)) store.delete(open.id)
    }
}

/**
 * [feed] as the form saves it with [at], [side] and [minutes]. A timed side, or one still running, gets an end that
 * matches its start and minutes once either changes, also when the clocks change in between; a side logged by hand
 * has none.
 */
fun Logbook.edited(
    feed: Entry.Breastfeed,
    at: LocalDateTime,
    side: Side,
    minutes: Int,
): Entry.Breastfeed {
    val moved = at != feed.at || minutes != feed.minutes
    val end =
        if ((feed.running || feed.ended != null) && moved) {
            val began = if (at == feed.at) momentOf(feed, Instant.now()) else at.asMoment()
            LocalDateTime.ofInstant(began.plus(Duration.ofMinutes(minutes.toLong())), ZoneId.systemDefault())
        } else {
            feed.ended
        }
    return feed.copy(at = at, side = side, minutes = minutes, ended = end)
}

/** Whether the entry with [id] is a breastfeed being timed. */
internal fun Logbook.isRunning(id: String): Boolean = (find(id) as? Entry.Breastfeed)?.running == true

/** The breastfeeds being timed now, newest first. */
fun Logbook.openFeeds(): List<Entry.Breastfeed> = entries.filterIsInstance<Entry.Breastfeed>().filter { it.running }

/**
 * The first side of the feed [side] belongs to: when the feed began. An earlier side belongs to the same feed
 * when it was on the other breast and ended as the next side began, stopped by the parent who started the
 * next side (as switching does, whichever parent switches).
 */
fun Logbook.firstSide(side: Entry.Breastfeed): Entry.Breastfeed {
    val seen = mutableSetOf(side.id)
    var first = side
    while (true) {
        first = sideBefore(first, seen) ?: return first
        seen += first.id
    }
}

/** The side of the same feed that came just before [next] (see [firstSide]), ignoring [seen]; null for a first side. */
fun Logbook.sideBefore(
    next: Entry.Breastfeed,
    seen: Set<String> = setOf(next.id),
): Entry.Breastfeed? =
    entries.filterIsInstance<Entry.Breastfeed>().firstOrNull {
        // A saved copy does not say who switched, so two sides brought in are joined without it.
        val switchedByNext = (it.changedBy ?: it.by) == next.by || (it.imported && next.imported)
        it.id !in seen && it.ended == next.at && switchedByNext && it.side != next.side
    }

/**
 * Whether [side] is the side a feed is counted by: the one with no side before it ([sideBefore]). Sides
 * switched within one second each look like the side before the other, a loop with no first side; then the
 * loop's side with the smallest id counts, so the feed counts once.
 */
fun Logbook.startsAFeed(side: Entry.Breastfeed): Boolean {
    val chain = mutableListOf(side.id)
    var before = sideBefore(side)
    while (before != null && before.id !in chain) {
        chain += before.id
        before = sideBefore(before)
    }
    return when (before?.id) {
        null -> chain.size == 1
        side.id -> side.id == chain.min()
        else -> false
    }
}

/** Whether a feed that has [run] this long should ask "Still feeding?". */
fun askStillFeeding(run: Duration): Boolean = run >= STILL_FEEDING_AFTER

/** The minutes in [passed]: a part minute counts as a whole one, and there is at least one. */
fun minutesIn(passed: Duration): Int =
    passed
        .plusSeconds(SECONDS_PER_MINUTE - 1)
        .toMinutes()
        .coerceAtLeast(1)
        .toInt()
