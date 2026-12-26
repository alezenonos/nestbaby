package com.alezenonos.nestbaby.logbook

import java.time.LocalDateTime

/**
 * What was logged yesterday up to the same time of day as now. Null for what was not logged at all that day, so a
 * day somebody forgot does not look like a change.
 */
data class YesterdaySoFar(
    val feeds: Int?,
    val bottleMillilitres: Int?,
    val nappies: Int?,
)

/** Yesterday's counts up to the time of [now], to put beside today's. */
fun Logbook.yesterdaySoFar(now: LocalDateTime): YesterdaySoFar {
    val until = now.minusDays(1)
    val day = entries.filter { it.at.toLocalDate() == until.toLocalDate() }

    // Null when none of it was logged that day, however late; otherwise what there was so far.
    fun <T : Entry> List<T>.soFar(count: (List<T>) -> Int): Int? {
        if (isEmpty()) return null
        return count(filter { !it.at.isAfter(until) })
    }
    return YesterdaySoFar(
        feeds = day.filter(::isFeed).soFar { it.size },
        bottleMillilitres = day.filterIsInstance<Entry.Bottle>().soFar { all -> all.sumOf { it.millilitres } },
        nappies = day.filterIsInstance<Entry.Nappy>().soFar { it.size },
    )
}

/** The quiet line under a count of today's: "4 by this time yesterday", or "530 ml by this time yesterday". */
fun byThisTimeText(
    count: Int,
    unit: String? = null,
): String = "${listOfNotNull(count, unit).joinToString(" ")} by this time yesterday"
