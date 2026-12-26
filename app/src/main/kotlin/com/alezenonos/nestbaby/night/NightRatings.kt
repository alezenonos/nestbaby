package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.reminders.within
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

private val ASKS_UNTIL = LocalTime.of(12, 0)
private const val DAYS_BEFORE = 6L

// The bars of the approved sketch.
private const val LOW = 0.26f
private const val MIDDLE = 0.6f

/** How hard a night was, with its [key] in the database and how much of the chart's height its [bar] fills. */
enum class Effort(
    val key: String,
    val label: String,
    val bar: Float,
) {
    EASY("easy", "Easy", LOW),
    SOME("some", "Some effort", MIDDLE),
    HARD("hard", "Hard", 1f),
}

/** One bar of the week: the [day] its night began, and the answer, or null when nobody gave one. */
data class RatedNight(
    val day: String,
    val effort: Effort?,
)

/** The night Today asks about at [now], by the day it began; null once the morning is over. */
fun nightToRate(now: LocalDateTime): LocalDate? {
    val asks = now.toLocalTime().within(NIGHT_ENDS, ASKS_UNTIL)
    return if (asks) now.toLocalDate().minusDays(1) else null
}

/** The seven nights up to [last]. */
fun weekOf(
    last: LocalDate,
    ratings: Map<LocalDate, Effort>,
): List<RatedNight> =
    (DAYS_BEFORE downTo 0).map { ago ->
        val night = last.minusDays(ago)
        RatedNight(night.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), ratings[night])
    }

/** The chart of [week] in words, for a screen reader. */
fun weekText(week: List<RatedNight>): String =
    "Last 7 nights: " +
        week.filter { it.effort != null }.joinToString { "${it.day} ${it.effort?.label.orEmpty().lowercase()}" }

/** The id of the answer about [night]: the same on both phones, so two answers meet on one row. */
internal fun ratingId(
    childId: String,
    night: LocalDate,
): String = UUID.nameUUIDFromBytes("night $childId $night".toByteArray()).toString()
