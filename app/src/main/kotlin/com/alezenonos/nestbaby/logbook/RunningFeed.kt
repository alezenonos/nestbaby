package com.alezenonos.nestbaby.logbook

import java.io.Serializable
import java.time.Duration
import java.time.LocalDateTime

private const val SECONDS_PER_MINUTE = 60L

/**
 * A breastfeed being timed right now: on [side] since [started], after any [earlier] sides of the
 * same feed, which are already finished.
 */
data class RunningFeed(
    val started: LocalDateTime,
    val side: Side,
    val earlier: List<Entry.Breastfeed> = emptyList(),
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }

    /** When the whole feed began, for the timer. */
    val began: LocalDateTime get() = earlier.firstOrNull()?.at ?: started

    /** The feed after switching to [newSide] at [at]: the side so far is closed off as its own entry. */
    fun switchTo(
        newSide: Side,
        at: LocalDateTime,
    ): RunningFeed = if (newSide == side) this else RunningFeed(at, newSide, earlier + segment(at))

    /** The breastfeeds to log when the timer stops at [end], one per side: part minutes round up, at least one. */
    fun finish(end: LocalDateTime): List<Entry.Breastfeed> = earlier + segment(end)

    private fun segment(end: LocalDateTime): Entry.Breastfeed {
        val seconds = Duration.between(started, end).seconds
        val minutes = ((seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE).coerceAtLeast(1)
        return Entry.Breastfeed(started, "You", side, minutes.toInt())
    }
}
