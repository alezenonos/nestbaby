package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.lastFeed
import com.alezenonos.nestbaby.logbook.timeText
import java.io.Serializable
import java.time.Duration
import java.time.LocalDateTime

private const val LAST_FED_HOURS = 24L

/**
 * One stay in the app, [opened] when: whether the night screen was [closed] in it, and the [stage] it is at since
 * the last tap at [tapped].
 */
data class NightVisit(
    val opened: LocalDateTime,
    val closed: Boolean = false,
    val stage: NightStage = NightStage.FIRST,
    val tapped: LocalDateTime = opened,
) : Serializable {
    /** Whether the night screen is on show at [now]. It never comes up over an app opened before the night. */
    fun shows(now: LocalDateTime): Boolean = !closed && nightOf(opened) != null && nightOf(now) != null

    /** The app opened again at [now]. */
    fun back(now: LocalDateTime): NightVisit = copy(opened = now, closed = false, stage = stage.reopened(tapped, now))

    fun go(
        stage: NightStage,
        now: LocalDateTime,
    ): NightVisit = copy(stage = stage, tapped = now)

    private companion object {
        private const val serialVersionUID = 1L
    }
}

/** The night screen's small print about the last feed; null when there was none in the last day. */
fun lastFedText(
    book: Logbook,
    now: LocalDateTime,
): String? =
    book
        .lastFeed()
        ?.takeIf { Duration.between(it.at, now).toHours() < LAST_FED_HOURS }
        ?.let { "Last fed ${timeText(it.at)}" + it.amount?.let { amount -> ", $amount" }.orEmpty() }
