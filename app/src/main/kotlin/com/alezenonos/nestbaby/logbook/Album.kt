package com.alezenonos.nestbaby.logbook

import java.time.LocalDate
import java.time.Period
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MONTHS_PER_YEAR = 12
private val MONTH = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)
private val MONTH_AND_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val LONG_DATE = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)

/** One month of the album: its [title], how old the baby was ([age], null before the birth) and its [memories]. */
data class AlbumMonth(
    val title: String,
    val age: String?,
    val memories: List<Memory>,
)

/** These memories by month, in the order they came, for the baby [name] who was [born] then. */
fun List<Memory>.album(
    name: String,
    born: LocalDate,
    today: LocalDate,
): List<AlbumMonth> =
    groupBy { YearMonth.from(it.date) }.map { (month, memories) ->
        val title = month.format(if (month.year == today.year) MONTH else MONTH_AND_YEAR)
        AlbumMonth(title, monthLine(month, name, born, today), memories)
    }

/**
 * Where the memory [id] is in the album, counting each month's heading and memories; the first of a month gives its
 * heading's place, so that both show. Null when it is not there.
 */
fun List<AlbumMonth>.placeOf(id: String): Int? {
    var heading = 0
    for (month in this) {
        val at = month.memories.indexOfFirst { it.id == id }
        if (at >= 0) return if (at == 0) heading else heading + 1 + at
        heading += 1 + month.memories.size
    }
    return null
}

/** What a [month] says beside its name: the birth, a birthday that has come, or how old the baby got in it. */
private fun monthLine(
    month: YearMonth,
    name: String,
    born: LocalDate,
    today: LocalDate,
): String? {
    val end = minOf(month.atEndOfMonth(), today)
    val years = month.year - born.year
    val birthday = born.plusYears(years.toLong())
    return when {
        month == YearMonth.from(born) -> "$name was born"
        end < born -> null
        years > 0 && birthday.month == month.month && birthday <= end -> "$name turned $years"
        else -> ageOn(born, end)
    }
}

/** How old the baby [born] then was on the [date] of a memory; null before the birth. */
fun ageAt(
    born: LocalDate,
    date: LocalDate,
): String? =
    when {
        date < born -> null
        date == born -> "The day of birth"
        else -> ageOn(born, date) + " old"
    }

/**
 * An age as "5 days", "3 weeks" or "11 months", and from the first birthday on as years with what has passed since
 * the last one: "1 year", "1 year and 3 days", "1 year and 1 week", "2 years and 2 months".
 */
private fun ageOn(
    born: LocalDate,
    date: LocalDate,
): String {
    val age = Period.between(born, date)
    val months = age.toTotalMonths()
    return when {
        months == 0L -> ageText(born, date).removeSuffix(" old")
        months < MONTHS_PER_YEAR -> plural(months, "month")
        else -> listOfNotNull(plural(age.years.toLong(), "year"), sinceBirthday(age)).joinToString(" and ")
    }
}

/** What of [age] has passed since the last birthday, in its largest whole unit; null on the day itself. */
private fun sinceBirthday(age: Period): String? =
    when {
        age.months > 0 -> plural(age.months.toLong(), "month")
        age.days >= DAYS_PER_WEEK -> plural(age.days.toLong() / DAYS_PER_WEEK, "week")
        age.days > 0 -> plural(age.days.toLong(), "day")
        else -> null
    }

/** The memory that comes before [memory] in the baby's life: the next one in this list, which is newest first. */
fun List<Memory>.before(memory: Memory): Memory? {
    val place = indexOfFirst { it.id == memory.id }
    return if (place < 0) null else getOrNull(place + 1)
}

/** A date in full, "Saturday 19 December 2026". */
fun longDateText(date: LocalDate): String = date.format(LONG_DATE)
