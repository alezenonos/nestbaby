package com.alezenonos.nestbaby.logbook

import java.time.Duration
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

/**
 * The moment something that began at [start] and took [minutes] ended, by this clock time: of an hour that comes twice,
 * the one that fits how long it took.
 */
internal fun LocalDateTime.endOf(
    start: Instant,
    minutes: Int,
    zone: ZoneId,
): Instant {
    val end = start.plus(Duration.ofMinutes(minutes.toLong()))
    val moments = zone.rules.getValidOffsets(this).map(::toInstant)
    return moments.minByOrNull { Duration.between(it, end).abs() } ?: atZone(zone).toInstant()
}

/** The moment this phone's clock time is now, or was: of an hour that comes twice, the latest that has come. */
internal fun LocalDateTime.asMoment(): Instant = momentBy(Instant.now(), ZoneId.systemDefault())

/**
 * How long before [now], this phone's clock time, [entry] began: the time that really passed, also over a night the
 * clocks change. Below zero when it began later.
 */
fun Logbook.passed(
    entry: Entry,
    now: LocalDateTime,
): Duration = now.asMoment().let { Duration.between(momentOf(entry, it), it) }
