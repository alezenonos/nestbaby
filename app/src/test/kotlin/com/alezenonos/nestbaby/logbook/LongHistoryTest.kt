package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.function.ThrowingSupplier
import java.time.Duration
import java.time.LocalDateTime
import kotlin.random.Random

/** The totals of a log of years: the same as asking every entry about every other, without taking as long. */
class LongHistoryTest {
    private val start = LocalDateTime.of(2026, 1, 1, 8, 0)

    // Many at the same few moments, so that bottles share one and sides follow each other in every way they can.
    private fun mixed(random: Random): List<Entry> =
        List(400) { i ->
            val at = start.plusMinutes(random.nextLong(60))
            val by = listOf("Sam", "Alex").random(random)
            val imported = random.nextBoolean()
            if (random.nextBoolean()) {
                val event = listOf(null, "1", "2").random(random).takeIf { imported }
                Entry.Bottle(at, by, 90, Milk.entries.random(random), id = "$i", imported = imported, event = event)
            } else {
                val ended = at.plusMinutes(random.nextLong(1, 20)).takeIf { random.nextInt(5) > 0 }
                val changedBy = listOf(null, "Sam", "Alex").random(random)
                Entry.Breastfeed(at, by, Side.entries.random(random), 5, "$i", changedBy, ended, imported)
            }
        }

    // The rules in the words of the import and timer designs, one entry against every other.
    private fun List<Entry>.partsOf(formula: Entry.Bottle) =
        filterIsInstance<Entry.Bottle>().filter {
            it.imported && formula.imported && it.at == formula.at && it.event == formula.event
        }

    private fun List<Entry>.before(next: Entry.Breastfeed) =
        filterIsInstance<Entry.Breastfeed>().firstOrNull {
            val same = (it.changedBy ?: it.by) == next.by || (it.imported && next.imported)
            it.id != next.id && it.ended == next.at && it.side != next.side && same
        }

    @Test
    fun `C3 every bottle and side is counted as when each is held against the whole log`() {
        repeat(20) { seed ->
            val book = Logbook(mixed(Random(seed)))
            book.entries.forEach { entry ->
                when (entry) {
                    is Entry.Bottle -> {
                        val parts = book.entries.partsOf(entry)
                        val rest = entry.milk == Milk.FORMULA && parts.any { it.milk == Milk.EXPRESSED }
                        assertEquals(!rest, book.isFeed(entry), "$seed: $entry")
                        val formula = parts.filter { entry.milk == Milk.EXPRESSED && it.milk == Milk.FORMULA }
                        assertEquals(listOf(entry) + formula, book.wholeBottle(entry), "$seed: $entry")
                    }
                    is Entry.Breastfeed ->
                        assertEquals(book.entries.before(entry), book.sideBefore(entry), "$seed: $entry")
                    else -> error("not made here")
                }
            }
        }
    }

    // Issue 193: with each entry held against every other this takes many times as long.
    @Test
    fun `the feeds of sixty thousand entries are counted in no time to speak of`() {
        val entries =
            List(60_000) { i ->
                val at = start.minusMinutes(i * 30L)
                if (i % 2 == 0) {
                    Entry.Bottle(at, "Sam", 90, Milk.FORMULA, id = "$i", imported = true, event = "$i")
                } else {
                    Entry.Breastfeed(at, "Sam", Side.LEFT, 10, id = "$i", ended = at.plusMinutes(10))
                }
            }
        val book = Logbook(entries)
        val count = ThrowingSupplier { book.entries.count(book::isFeed) }
        val feeds = assertTimeoutPreemptively(Duration.ofSeconds(5), count)
        assertEquals(60_000, feeds)
    }
}
