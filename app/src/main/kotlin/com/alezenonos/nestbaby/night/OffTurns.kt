package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.reminders.within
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
 * When this phone's parent is off at night: [usual] every night, null for never. In the night the parents last
 * [swapped] in, it is the times in [thatNight] instead.
 */
data class OffTurns(
    val usual: OffTime?,
    val swapped: LocalDateTime? = null,
    val thatNight: List<OffTime> = emptyList(),
) {
    /**
     * When a reminder due at [at] rings: at [at], or in the morning when it falls in the other parent's turn.
     * Not when this parent's turn begins: that would wake them for something long over.
     */
    fun ringTime(at: LocalDateTime): LocalDateTime {
        val night = nightOf(at)
        val off = if (night == swapped?.let(::nightOf)) thatNight else listOfNotNull(usual)
        val quiet = night != null && off.any { at.toLocalTime().within(it.from, it.to) }
        return if (quiet) night.plusDays(1).atTime(NIGHT_ENDS) else at
    }

    /**
     * These turns, told after the phone knew [before]. The plan keeps only the parents' last swap, so the time off
     * before an earlier one in the same night comes from [before]: reminders from then still wait.
     */
    fun following(before: OffTurns?): OffTurns {
        val sameNight = swapped != null && before?.swapped != null && nightOf(before.swapped) == nightOf(swapped)
        if (!sameNight) return this
        val time = swapped.toLocalTime()
        val kept = before.thatNight.mapNotNull { it.endingBy(time) }
        val told = before.swapped == swapped
        return copy(thatNight = if (told) before.thatNight else kept + thatNight.filter { it.from == time })
    }

    /** This as one line of text, which [of] reads back. */
    fun text(): String =
        (listOf(usual?.from, usual?.to, swapped) + thatNight.flatMap { listOf(it.from, it.to) })
            .joinToString(SEPARATOR) { it?.toString().orEmpty() }

    companion object {
        private const val SEPARATOR = "|"
        private const val PARTS_BEFORE_NIGHT = 3

        /** What [text] holds, or null if there is nothing it can read. */
        fun of(text: String?): OffTurns? =
            runCatching {
                val parts = text.orEmpty().split(SEPARATOR)
                val (from, to, swapped) = parts
                OffTurns(
                    if (from.isEmpty()) null else time(from, to),
                    swapped.ifEmpty { null }?.let(LocalDateTime::parse),
                    parts.drop(PARTS_BEFORE_NIGHT).chunked(2) { (from, to) -> time(from, to) },
                )
            }.getOrNull()

        private fun time(
            from: String,
            to: String,
        ) = OffTime(LocalTime.parse(from), LocalTime.parse(to))
    }
}
