package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val DAYS_PER_WEEK = 7
private const val TERM_DAYS = 40 * DAYS_PER_WEEK

/** Born at 37 weeks or later is term. */
private const val TERM_EARLIEST = 37 * DAYS_PER_WEEK

/** Born before 32 weeks, a baby is counted from the due date for longer. */
private const val VERY_EARLY = 32 * DAYS_PER_WEEK

/** Only catches slips in a date: no baby is born before this. */
private const val SHORTEST = 20 * DAYS_PER_WEEK

/** The published curves for a baby born early start two weeks after the due date. */
private const val CURVES_START = 2 * DAYS_PER_WEEK

/** What the app says wherever it counts from the due date. The same is in the terms of use. */
const val EARLY_CAVEAT =
    "This follows published guidance for growth charts. No health professional has checked it for this app, " +
        "and your baby's doctor may count differently. Ask them if you are unsure."

/**
 * A baby [born] before the date it was [due]. The growth curves count from the due date only for a baby born
 * before 37 weeks, and only for a time; the sources are in docs/reports/2026-12-25-born-early.md.
 */
data class BornEarly(
    val born: LocalDate,
    val due: LocalDate,
) {
    private val days = ChronoUnit.DAYS.between(born, due).toInt()
    private val atBirth = TERM_DAYS - days

    /** What is wrong with the two dates, in words for the parent; null when nothing is. */
    val problem: String?
        get() =
            when {
                days <= 0 -> "The due date is not after the birth date. Leave it out for a baby who was not early."
                atBirth < SHORTEST -> "That is more than 20 weeks early. Check both dates."
                else -> null
            }

    /** Whether the curves count from the due date. */
    val corrected get() = problem == null && atBirth < TERM_EARLIEST

    /** The last day they do: one year after the due date, or two for a baby born before 32 weeks. */
    val until: LocalDate get() = due.plusYears(if (atBirth < VERY_EARLY) 2 else 1)

    /** The date the baby's age counts from on [day]: the due date while [corrected], for as long as the curves do. */
    fun ageFrom(day: LocalDate): LocalDate = if (corrected && !day.isAfter(until)) due else born

    /** How early, "5 weeks and 4 days early, at 34 weeks and 3 days". */
    val text get() = "${weeksText(days)} early, at ${weeksText(atBirth)}"

    /** What the due date does to the growth curves. */
    val effect: String
        get() =
            if (corrected) {
                "Born $text. The growth curves start two weeks after the due date and count from it until " +
                    "${dateText(until)}, then from birth again."
            } else {
                "Born $text. The growth curves stay as they are: they change only for a baby born before 37 weeks."
            }

    /**
     * [published] by this baby's age from birth: each point moved to when the baby is that old counted from
     * the due date, and as published once that counting ends.
     */
    fun curve(published: GrowthCurve): GrowthCurve {
        if (!corrected) return published
        val last = ChronoUnit.DAYS.between(born, until)
        val counted =
            published.points
                .filter { it.ageDays >= CURVES_START }
                .map { it.copy(ageDays = it.ageDays + days) }
                .filter { it.ageDays <= last }
        return published.copy(points = counted + published.points.filter { it.ageDays > last })
    }
}

/** Saves the due date of a baby born early, on the baby itself, so both parents see the same. */
class DueDate(
    context: Flow<LogContext?>,
    scope: CoroutineScope,
    private val save: suspend (childId: String, due: String?) -> Unit,
) {
    private val writes = FamilyWrites(context, scope)

    /** Null takes the date out, and the curves count from birth again. */
    fun choose(due: LocalDate?) = writes.write { save(it.childId, due?.toString()) }
}

/** [days] as "5 weeks and 4 days", "4 weeks" or "3 days". */
private fun weeksText(days: Int): String =
    listOf(days / DAYS_PER_WEEK to "week", days % DAYS_PER_WEEK to "day")
        .filter { (count, _) -> count > 0 }
        .joinToString(" and ") { (count, unit) -> if (count == 1) "1 $unit" else "$count ${unit}s" }
