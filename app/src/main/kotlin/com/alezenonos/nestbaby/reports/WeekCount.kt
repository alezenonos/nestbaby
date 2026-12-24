package com.alezenonos.nestbaby.reports

import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * A part of the app a usage summary can name. The health forms are missing on purpose: that a family logs
 * medicine is itself health information. A form counts under its part, so breast or bottle is not told apart.
 */
enum class Part(
    val key: String,
    val label: String,
) {
    FEEDING("feeding", "feeding"),
    NAPPIES("nappies", "nappies"),
    GROWTH("growth", "growth"),
    MEMORIES("memories", "memories"),
    REMINDERS("reminders", "reminders"),
    IMPORT("import", "import"),
    COPY("save_a_copy", "save a copy"),
    INVITES("invites", "invites"),
}

/** The parts with a form, which a parent can leave without saving. */
val FORM_PARTS = listOf(Part.FEEDING, Part.NAPPIES, Part.GROWTH, Part.MEMORIES)

/** The part [entry] belongs to; null for a health entry, which a summary never names. */
fun partOf(entry: Entry): Part? =
    when {
        entry is Entry.Growth -> Part.GROWTH
        entry.category == Category.FEED -> Part.FEEDING
        entry.category == Category.NAPPY -> Part.NAPPIES
        else -> null
    }

/** What one phone did in the week that begins on [monday], counted on the phone. */
data class WeekCount(
    val monday: LocalDate,
    val days: Set<DayOfWeek> = emptySet(),
    val entries: Int = 0,
    val used: Set<Part> = emptySet(),
    val left: Map<Part, Int> = emptyMap(),
    val problems: Int = 0,
) {
    /** The rough number of days the app was opened. */
    val daysText: String
        get() =
            when {
                days.size <= FEW_DAYS -> "1 to 2"
                days.size <= SOME_DAYS -> "3 to 5"
                else -> "6 to 7"
            }

    /** The rough number of entries saved. */
    val entriesText: String
        get() =
            when {
                entries == 0 -> NONE
                entries <= FEW_ENTRIES -> "1 to 10"
                entries <= SOME_ENTRIES -> "11 to 50"
                else -> "more than 50"
            }

    fun leftText(part: Part): String = rough(left[part] ?: 0)

    val problemsText: String get() = rough(problems)

    fun opened(day: LocalDate) = copy(days = days + day.dayOfWeek)

    fun saved(entry: Entry) = copy(entries = entries + 1, used = used + setOfNotNull(partOf(entry)))

    fun used(part: Part) = copy(used = used + part)

    /** [part]'s form was closed without saving. */
    fun left(part: Part) = copy(left = left + (part to (left[part] ?: 0) + 1))

    fun problem() = copy(problems = problems + 1)

    /** This count as text to keep on the phone; [read] reads it back. */
    fun text(): String =
        listOf(
            monday.toString(),
            days.joinToString(",") { it.name },
            entries.toString(),
            used.joinToString(",") { it.name },
            left.entries.joinToString(",") { "${it.key.name}=${it.value}" },
            problems.toString(),
        ).joinToString("|")

    companion object {
        const val NONE = "none"
        private const val FEW_DAYS = 2
        private const val SOME_DAYS = 5
        private const val FEW_ENTRIES = 10
        private const val SOME_ENTRIES = 50
        private const val A_FEW = 3

        /** An empty count for the week [day] is in. */
        fun of(day: LocalDate) = WeekCount(day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))

        fun read(text: String): WeekCount {
            val parts = text.split("|").iterator()
            return WeekCount(
                monday = LocalDate.parse(parts.next()),
                days =
                    parts
                        .next()
                        .items()
                        .map(DayOfWeek::valueOf)
                        .toSet(),
                entries = parts.next().toInt(),
                used =
                    parts
                        .next()
                        .items()
                        .map(Part::valueOf)
                        .toSet(),
                left =
                    parts.next().items().associate {
                        Part.valueOf(it.substringBefore("=")) to it.substringAfter("=").toInt()
                    },
                problems = parts.next().toInt(),
            )
        }

        private fun String.items() = split(",").filter { it.isNotEmpty() }

        private fun rough(count: Int): String =
            when {
                count == 0 -> NONE
                count <= A_FEW -> "a few"
                else -> "many"
            }
    }
}
