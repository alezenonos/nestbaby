package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.feeding.foodsUsed
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import java.util.Locale

/** What a number of the year is about, which picks its colour. */
enum class YearAbout { FEEDS, NAPPIES, NIGHTS, FOODS }

/** One number of the year as the page shows it: "2,699" over "feeds". */
data class YearTotal(
    val number: String,
    val label: String,
    val about: YearAbout,
)

private const val MINUTES = 60
private const val MILLILITRES = 1000
private const val MORNING = 6
private const val TEN = 10

/** The numbers of the year in this logbook, of which these are the [feeds]; those that nobody logged are left out. */
internal fun Logbook.totals(feeds: List<Entry>): List<YearTotal> {
    val litres = entries.filterIsInstance<Entry.Bottle>().sumOf { it.millilitres } / MILLILITRES
    val hours = entries.filterIsInstance<Entry.Breastfeed>().sumOf { it.minutes ?: 0 } / MINUTES
    val foods = foodsUsed().size
    return listOfNotNull(
        total(feeds.size, "feed", YearAbout.FEEDS),
        total(entries.count { it is Entry.Nappy }, "nappy", YearAbout.NAPPIES, "nappies"),
        total(litres, "litre of milk from bottles", YearAbout.FEEDS, "litres of milk from bottles"),
        total(hours, "hour of breastfeeding", YearAbout.FEEDS, "hours of breastfeeding"),
        total(
            feeds.count { it.at.hour < MORNING },
            "feed between midnight and $MORNING",
            YearAbout.NIGHTS,
            "feeds between midnight and $MORNING",
        ),
        total(foods, "food tasted", YearAbout.FOODS, "foods tasted")?.copy(number = roughly(foods)),
    )
}

/** So many of [one], or of [many]; null for none. */
private fun total(
    count: Int,
    one: String,
    about: YearAbout,
    many: String = "${one}s",
): YearTotal? {
    if (count == 0) return null
    return YearTotal(String.format(Locale.ENGLISH, "%,d", count), if (count == 1) one else many, about)
}

/** "Over 40", as one food can be written two ways; a few are easy to check, so they are given as they are. */
private fun roughly(count: Int): String = if (count <= TEN) "$count" else "Over ${(count - 1) / TEN * TEN}"
