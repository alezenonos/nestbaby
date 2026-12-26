package com.alezenonos.nestbaby.logbook

import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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

/**
 * An immutable list of entries, always newest first. Serializable so it survives screen rotation. [moments] is when
 * each entry was, by its id, where that is known: on the night the clocks go back, a clock time alone does not say.
 */
class Logbook(
    entries: List<Entry>,
    private val moments: Map<String, Instant> = emptyMap(),
) : Serializable {
    val entries: List<Entry> = entries.sortedByDescending { momentOf(it) }

    @Transient
    private var found: Neighbours? = null

    /** The entries by when they were. Worked out when first asked for, and not saved, as it comes from the entries. */
    internal val neighbours: Neighbours get() = found ?: Neighbours(this).also { found = it }

    private companion object {
        private const val serialVersionUID = 1L
    }

    /**
     * The moment of [entry]'s start; without a known one, the latest its clock time has been on this phone by [now], or
     * the first when it has not.
     */
    fun momentOf(
        entry: Entry,
        now: Instant = Instant.MIN,
    ): Instant = moments[entry.id] ?: entry.at.momentBy(now, ZoneId.systemDefault())

    /** Only the entries [keep] says, each at the moment it had. */
    internal fun filter(keep: (Entry) -> Boolean): Logbook = Logbook(entries.filter(keep), moments)

    /** A new logbook with [entry] added in its place by time. */
    fun add(entry: Entry): Logbook = Logbook(entries + entry, moments)

    /** The entry with [id], or null. */
    fun find(id: String): Entry? = entries.firstOrNull { it.id == id }

    /** A new logbook with the entry of the same id swapped for [entry]; an unknown id changes nothing. */
    fun replace(entry: Entry): Logbook {
        val swapped = entries.map { if (it.id == entry.id) entry else it }
        return Logbook(swapped, moments - entry.id)
    }

    /** A new logbook without the entry with [id]. */
    fun remove(id: String): Logbook = filter { it.id != id }

    /** Entries grouped by day, newest day first. */
    fun byDay(): List<Day> = entries.groupBy { it.at.toLocalDate() }.map { (date, list) -> Day(date, list) }

    /** Only the entries of [category]; null keeps everything. */
    fun only(category: Category?): Logbook {
        if (category == null) return this
        return filter { it.category == category }
    }

    /** Whether a feed is counted by [entry]: a side that continues one (switched breast) is part of that feed. */
    internal fun isFeed(entry: Entry) =
        when (entry) {
            is Entry.Breastfeed -> startsAFeed(entry)
            is Entry.Bottle -> !isRestOfABottle(entry)
            else -> entry.category == Category.FEED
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
