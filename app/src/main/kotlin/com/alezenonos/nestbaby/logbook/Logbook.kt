package com.alezenonos.nestbaby.logbook

import java.io.Serializable
import java.time.LocalDate

/** One day's entries, newest first. */
data class Day(
    val date: LocalDate,
    val entries: List<Entry>,
)

/** The counts the Today screen shows for one day. */
data class DaySummary(
    val feeds: Int,
    val bottleMillilitres: Int,
    val nappies: Int,
    val wet: Int,
    val dirty: Int,
    val health: Int,
)

/** An immutable list of entries, always newest first. Serializable so it survives screen rotation. */
class Logbook(
    entries: List<Entry>,
) : Serializable {
    val entries: List<Entry> = entries.sortedByDescending { it.at }

    private companion object {
        private const val serialVersionUID = 1L
    }

    /** A new logbook with [entry] added in its place by time. */
    fun add(entry: Entry): Logbook = Logbook(entries + entry)

    /** The entry with [id], or null. */
    fun find(id: String): Entry? = entries.firstOrNull { it.id == id }

    /** A new logbook with the entry of the same id swapped for [entry]; an unknown id changes nothing. */
    fun replace(entry: Entry): Logbook = Logbook(entries.map { if (it.id == entry.id) entry else it })

    /** A new logbook without the entry with [id]. */
    fun remove(id: String): Logbook = Logbook(entries.filterNot { it.id == id })

    /** Entries grouped by day, newest day first. */
    fun byDay(): List<Day> = entries.groupBy { it.at.toLocalDate() }.map { (date, list) -> Day(date, list) }

    /** Only the entries of [category]; null keeps everything. */
    fun only(category: Category?): Logbook {
        if (category == null) return this
        return Logbook(entries.filter { it.category == category })
    }

    /** Whether a feed is counted by [entry]: a side that continues one (switched breast) is part of that feed. */
    internal fun isFeed(entry: Entry) =
        when (entry) {
            is Entry.Breastfeed -> startsAFeed(entry)
            is Entry.Bottle -> !isRestOfABottle(entry)
            else -> entry.category == Category.FEED
        }

    // An import brings in a bottle of both milks as two entries of one moment; the breast milk counts for both.
    private fun isRestOfABottle(bottle: Entry.Bottle) =
        bottle.imported &&
            bottle.milk == Milk.FORMULA &&
            entries.any { it is Entry.Bottle && it.imported && it.milk == Milk.EXPRESSED && it.at == bottle.at }

    /** All of the bottle that [bottle] counts for: itself, and the formula an import brought in with it. */
    internal fun wholeBottle(bottle: Entry.Bottle): List<Entry.Bottle> {
        val mixed = bottle.imported && bottle.milk == Milk.EXPRESSED
        val rest = entries.filterIsInstance<Entry.Bottle>().filter { it.at == bottle.at && isRestOfABottle(it) }
        return listOf(bottle) + if (mixed) rest else emptyList()
    }

    /** The counts for [date]. */
    fun summary(date: LocalDate): DaySummary {
        val day = entries.filter { it.at.toLocalDate() == date }
        val feeds = day.filter(::isFeed)
        val nappies = day.filterIsInstance<Entry.Nappy>()
        return DaySummary(
            feeds = feeds.size,
            bottleMillilitres = day.filterIsInstance<Entry.Bottle>().sumOf { it.millilitres },
            nappies = nappies.size,
            wet = nappies.count { it.kind == NappyKind.WET || it.kind == NappyKind.BOTH },
            dirty = nappies.count { it.kind == NappyKind.DIRTY || it.kind == NappyKind.BOTH },
            health = day.count { it.category == Category.HEALTH },
        )
    }
}

/** The largest bottle a parent can log, in millilitres. */
const val MAX_BOTTLE_ML = 400
private const val STEP_ML = 10

/** The bottle amount after one tap on + ([up]) or −, kept between 0 and [MAX_BOTTLE_ML]. */
fun stepAmount(
    millilitres: Int,
    up: Boolean,
): Int = (millilitres + if (up) STEP_ML else -STEP_ML).coerceIn(0, MAX_BOTTLE_ML)

/** Where the breastfeed minutes stepper starts. */
const val START_MINUTES = 10

/** The longest breastfeed the minutes stepper allows. */
const val MAX_MINUTES = 180

/** Breastfeed minutes after one tap on + ([up]) or −, kept between 1 and 180. */
fun stepMinutes(
    minutes: Int,
    up: Boolean,
): Int = (minutes + if (up) 1 else -1).coerceIn(1, MAX_MINUTES)

private const val START_GRAMS = 20
private const val STEP_GRAMS = 5
private const val MAX_GRAMS = 500

/**
 * Solids grams after one tap on + ([up]) or −, by 5 up to 500. Null means not weighed: the first + starts
 * at 20, and stepping down to nothing is not weighed again.
 */
fun stepGrams(
    grams: Int?,
    up: Boolean,
): Int? =
    when {
        grams == null -> START_GRAMS.takeIf { up }
        up -> (grams + STEP_GRAMS).coerceAtMost(MAX_GRAMS)
        else -> (grams - STEP_GRAMS).takeIf { it > 0 }
    }
