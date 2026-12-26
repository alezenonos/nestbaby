package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.reminders.within
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** A part of the night, from [from] up to but not including [to]. */
data class OffTime(
    val from: LocalTime,
    val to: LocalTime,
) {
    /** The part of this before [end], a time of the same night; null when none of it is. */
    internal fun endingBy(end: LocalTime): OffTime? =
        when {
            end == from || end.within(NIGHT_BEGINS, from) -> null
            end.within(from, to) -> copy(to = end)
            else -> this
        }
}

/**
 * When this phone's parent is off at night: [usual] every night, and in the night of [swapped] the time in
 * [thatNight] instead. Null is no time at all.
 */
data class OffTurns(
    val usual: OffTime?,
    val swapped: LocalDate? = null,
    val thatNight: OffTime? = null,
) {
    /**
     * When a reminder due at [at] rings: at [at], or in the morning when it falls in the other parent's turn.
     * Not when this parent's turn begins: that would wake them for something long over.
     */
    fun ringTime(at: LocalDateTime): LocalDateTime {
        val night = nightOf(at)
        val off = if (night == swapped) thatNight else usual
        val quiet = night != null && off != null && at.toLocalTime().within(off.from, off.to)
        return if (quiet) night.plusDays(1).atTime(NIGHT_ENDS) else at
    }

    /** This as one line of text, which [of] reads back. */
    fun text(): String =
        listOf(usual?.from, usual?.to, swapped, thatNight?.from, thatNight?.to)
            .joinToString(SEPARATOR) { it?.toString().orEmpty() }

    companion object {
        private const val SEPARATOR = "|"

        /** What [text] holds, or null if there is nothing it can read. */
        fun of(text: String?): OffTurns? =
            runCatching {
                val (from, to, night, nightFrom, nightTo) = text.orEmpty().split(SEPARATOR)
                OffTurns(time(from, to), night.ifEmpty { null }?.let(LocalDate::parse), time(nightFrom, nightTo))
            }.getOrNull()

        private fun time(
            from: String,
            to: String,
        ) = if (from.isEmpty()) null else OffTime(LocalTime.parse(from), LocalTime.parse(to))
    }
}
