package com.alezenonos.nestbaby.logbook

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The moment this clock time is in [zone]. On the night the clocks go back an hour comes twice; a time in it is the
 * latest that has already come by [now], as a parent logs what just happened, or the first when neither has.
 */
internal fun LocalDateTime.momentBy(
    now: Instant,
    zone: ZoneId,
): Instant {
    val moments = zone.rules.getValidOffsets(this).map(::toInstant)
    return moments.lastOrNull { it <= now } ?: atZone(zone).toInstant()
}
