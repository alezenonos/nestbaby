package com.alezenonos.nestbaby.quicklog

import com.alezenonos.nestbaby.feeding.lastFormula
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.startsAFeed
import com.alezenonos.nestbaby.logbook.timeText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

private const val TOP = 3
private const val DAYS_COUNTED = 14L

/** What a family that has logged nothing yet is offered first. */
private val usualKinds = listOf(LogKind.BREASTFEED, LogKind.BOTTLE, LogKind.NAPPY)
private val usualAmounts = listOf(60, 90, 120)

/**
 * The entries that decide what is common: those of the 14 days before the week [today] is in, so the sheet
 * changes on a Monday at most, never from one tap to the next.
 */
private fun Logbook.recent(today: LocalDate): List<Entry> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = monday.minusDays(DAYS_COUNTED)..<monday
    return entries.filter { it.at.toLocalDate() in days }
}

/** The three of the [offered] kinds logged most, most logged first (see [recent]); a feed on both sides counts once. */
fun Logbook.mostLogged(
    today: LocalDate,
    offered: Collection<LogKind>,
): List<LogKind> {
    val counts =
        recent(today)
            .filter { it !is Entry.Breastfeed || startsAFeed(it) }
            .groupingBy { it.kind }
            .eachCount()
    val inOrder = usualKinds + (LogKind.entries - usualKinds)
    return inOrder.filter { it in offered }.sortedByDescending { counts[it] ?: 0 }.take(TOP)
}

/**
 * Three amounts to offer for a bottle of [milk], smallest first: those logged most (see [recent]), then
 * common ones.
 */
fun Logbook.usualAmounts(
    today: LocalDate,
    milk: Milk,
): List<Int> {
    val counts =
        recent(today)
            .filterIsInstance<Entry.Bottle>()
            .filter { it.milk == milk && it.millilitres > 0 }
            .groupingBy { it.millilitres }
            .eachCount()
    val mostLogged = counts.entries.sortedByDescending { it.value }.map { it.key }
    return (mostLogged + usualAmounts).distinct().take(TOP).sorted()
}

/** The newest bottle logged, or null when there is none. */
fun Logbook.lastBottle(): Entry.Bottle? = entries.filterIsInstance<Entry.Bottle>().firstOrNull()

/** A bottle of [millilitres] at [at] with the milk last used and, for formula, the last brand and variation. */
fun Logbook.nextBottle(
    millilitres: Int,
    at: LocalDateTime,
): Entry.Bottle {
    val milk = lastBottle()?.milk ?: Milk.FORMULA
    val (brand, variation) = lastFormula().takeIf { milk == Milk.FORMULA } ?: ("" to "")
    return Entry.Bottle(at, YOU, millilitres, milk, brand = brand, variation = variation)
}

/** The heading over a bottle's buttons, naming the milk they save: "Bottle, Kendamil Goat". */
fun bottleTitle(bottle: Entry.Bottle): String {
    val formula = listOf(bottle.brand, bottle.variation).filter { it.isNotBlank() }.joinToString(" ")
    return "Bottle, " + formula.ifEmpty { bottle.milk.label.lowercase() }
}

/** The breast to start on: the one not used last, or null when no breastfeed was logged. */
fun Logbook.nextSide(): Side? {
    val last = entries.filterIsInstance<Entry.Breastfeed>().firstOrNull() ?: return null
    return if (last.side == Side.LEFT) Side.RIGHT else Side.LEFT
}

/** What was last logged of [kind] and when, so the other parent does not log it again. */
fun Logbook.lastLogged(
    kind: LogKind,
    now: LocalDateTime,
): String {
    val last = entries.firstOrNull { it.kind == kind } ?: return "Nothing logged yet"
    val time = timeText(last.at)
    val today = now.toLocalDate()
    val what = last.inShort()
    val day = last.at.toLocalDate()
    return when {
        last is Entry.Breastfeed && last.running -> "Feeding on the ${last.side.label} since $time"
        day == today -> if (what == null) "Last today at $time" else "Last $what at $time"
        day == today.minusDays(1) -> if (what == null) "Last yesterday at $time" else "Last $what, yesterday at $time"
        else -> listOfNotNull("Last", what, "on", dateText(day)).joinToString(" ")
    }
}

/** The one thing worth saying about this entry in a line that has its kind already, or null. */
private fun Entry.inShort(): String? =
    when (this) {
        is Entry.Bottle -> "$millilitres ml".takeIf { millilitres > 0 }
        is Entry.Nappy -> kind.label
        is Entry.Breastfeed -> side.label
        else -> null
    }

/** What the bar says after one tap saved [bottle]. */
fun savedText(bottle: Entry.Bottle): String = "Bottle, ${bottle.millilitres} ml saved"

/** What the bar says after one tap saved [nappy]. */
fun savedText(nappy: Entry.Nappy): String = "${nappy.kind.label.replaceFirstChar { it.uppercase() }} nappy saved"
