package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.logbook.ANOTHER_APP
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.GrowthMeasure
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.SOMEONE
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.startsAFeed
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The ways to feed that the page tells apart, in the order its chart stacks them. */
enum class FeedKind(
    val label: String,
) {
    BREASTFEEDS("Breastfeeds"),
    BOTTLES("Bottles"),
    MEALS("Solid meals"),
}

/**
 * What [measure] was [first] and [last] in the year, and the [dates]; [first] is null when it was measured on one day.
 */
data class Grown(
    val measure: GrowthMeasure,
    val first: String?,
    val last: String,
    val dates: String,
)

/**
 * The first year of a baby [born] then, in numbers: how it [grew][growth], the [totals], the feeds in each of its
 * twelve [months] of life, and what they were [counted] from. What nobody logged is not in it.
 */
data class FirstYear(
    val born: LocalDate,
    val growth: List<Grown>,
    val totals: List<YearTotal>,
    val months: List<Map<FeedKind, Int>>,
    val counted: String,
) {
    /** The day before the first birthday. */
    val lastDay: LocalDate get() = born.plusYears(1).minusDays(1)

    /** "19 December 2025 to 18 December 2026". */
    val dates: String get() = "${born.format(DAY)} to ${lastDay.format(DAY)}"
}

private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

private const val MONTHS = 12

/** "Mia's first year". */
fun firstYearTitle(name: String): String = "$name's first year"

/** Whether a baby [born] then has a whole first year to look back on by [today]. */
fun hadFirstYear(
    born: LocalDate,
    today: LocalDate,
): Boolean = today >= born.plusYears(1)

/**
 * The first year of the baby [born] then, from birth to the day before the first birthday; null when nothing that it
 * tells was logged. [me] is the signed-in parent's own name, as "You" on paper would mean nobody.
 */
fun Logbook.firstYear(
    born: LocalDate,
    me: String?,
): FirstYear? {
    val birthday = born.plusYears(1)
    val year = Logbook(entries.filter { it.at.toLocalDate() >= born && it.at.toLocalDate() < birthday && it.told() })
    if (year.entries.isEmpty()) return null
    val feeds =
        year.entries.filter { it.category == Category.FEED && (it !is Entry.Breastfeed || year.startsAFeed(it)) }
    val starts = List(MONTHS) { born.plusMonths(it.toLong()) }
    val byMonth = feeds.groupBy { feed -> starts.indexOfLast { it <= feed.at.toLocalDate() } }
    return FirstYear(
        born = born,
        growth = GrowthMeasure.entries.mapNotNull { year.grown(it, born) },
        totals = year.totals(feeds),
        months = List(MONTHS) { month -> byMonth[month].orEmpty().groupingBy { it.kind() }.eachCount() },
        counted = year.counted(feeds, ChronoUnit.DAYS.between(born, birthday), me),
    )
}

/** Whether the page tells of entries like this one. */
private fun Entry.told() = category == Category.FEED || this is Entry.Nappy || this is Entry.Growth

private fun Entry.kind() =
    when (this) {
        is Entry.Breastfeed -> FeedKind.BREASTFEEDS
        is Entry.Bottle -> FeedKind.BOTTLES
        else -> FeedKind.MEALS
    }

private fun Logbook.grown(
    measure: GrowthMeasure,
    born: LocalDate,
): Grown? {
    val measured =
        entries.filterIsInstance<Entry.Growth>().reversed().mapNotNull { entry ->
            measure.of(entry)?.let { entry.at.toLocalDate() to measure.text(it) }
        }
    if (measured.isEmpty()) return null
    val (from, first) = measured.first()
    val (to, last) = measured.last()
    val began = if (from == born) "At birth" else from.format(DAY)
    return if (from == to) {
        Grown(measure, null, last, began)
    } else {
        Grown(measure, first, last, "$began to ${to.format(DAY)}")
    }
}

/** Who logged what is counted, and on how many of the [days] there were [feeds]. */
private fun Logbook.counted(
    feeds: List<Entry>,
    days: Long,
    me: String?,
): String {
    val by = entries.map { it.by }.distinct()
    val names =
        by
            .filter { it != ANOTHER_APP && it != SOMEONE }
            .mapNotNull { if (it == YOU) me else it }
            .distinct()
            .sorted() + listOfNotNull("others".takeIf { SOMEONE in by })
    val from =
        listOfNotNull(
            names.takeIf { it.isNotEmpty() }?.let { "what ${it.listed()} logged" },
            "what was brought in from another app".takeIf { ANOTHER_APP in by },
        )
    val fed = feeds.map { it.at.toLocalDate() }.distinct().size
    return listOfNotNull(
        from.takeIf { it.isNotEmpty() }?.let { "Counted from ${it.joinToString(" and ")}." },
        "Feeds were logged on $fed of the $days days.".takeIf { fed > 0 },
    ).joinToString(" ")
}

/** "Alex, Popi and Sam". */
private fun List<String>.listed() = if (size == 1) single() else "${dropLast(1).joinToString(", ")} and ${last()}"

/** The memory whose photo the page starts with: the newest up to the first birthday of one [born] then, or the next. */
fun List<Memory>.startWith(born: LocalDate): Memory? {
    val birthday = born.plusYears(1)
    return filter { it.date <= birthday }.maxByOrNull { it.date } ?: minByOrNull { it.date }
}
