package com.alezenonos.nestbaby.logbook

import java.time.Duration
import java.time.LocalDateTime

/** The allergies on one line for the forms where they matter; null when this phone has none. */
fun List<HealthItem>.allergyLine(): String? {
    val names = allergies().map { it.name }
    return if (names.isEmpty()) null else "Allergies: ${names.joinToString(", ")}"
}

/**
 * The current conditions Today shows: to a [guest] every one shared with them, to a parent, who knows them
 * already, only those with a cream to put on.
 */
fun List<HealthItem>.onToday(guest: Boolean): List<HealthItem> {
    val current = currentConditions()
    return if (guest) current else current.filter { it.cream.isNotBlank() }
}

/** The last time [cream] was put on, however its name was capitalised; null when it never was. */
fun Logbook.lastCream(cream: String): Entry.Cream? =
    entries.filterIsInstance<Entry.Cream>().firstOrNull { it.name.trim().equals(cream.trim(), ignoreCase = true) }

/** The cream names already logged, newest first, each once. */
fun Logbook.creamNames(): List<String> = entries.filterIsInstance<Entry.Cream>().map { it.name }.distinct()

/** Whether a cream was put on [last] less than a minute before [now], so a second tap is taken as a slip. */
fun justApplied(
    last: LocalDateTime?,
    now: LocalDateTime,
): Boolean = last != null && Duration.between(last, now).toMinutes() == 0L

/** When something was, inside a sentence: "at 11:42", "yesterday at 11:42" or "on 20-12-2026 at 11:42". */
fun momentText(
    at: LocalDateTime,
    now: LocalDateTime,
): String {
    val time = "at ${timeText(at)}"
    return when (at.toLocalDate()) {
        now.toLocalDate() -> time
        now.toLocalDate().minusDays(1) -> "yesterday $time"
        else -> "on ${dateText(at.toLocalDate())} $time"
    }
}
