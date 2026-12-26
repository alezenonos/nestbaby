package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** The clock the tests' phones are on unless they say otherwise. */
internal val nicosia: ZoneId = ZoneId.of("Asia/Nicosia")

/** A reminder that rings when the phone's clock says [at]. */
internal fun reminder(
    kind: ReminderKind,
    since: LocalDateTime,
    at: LocalDateTime,
    zone: ZoneId = nicosia,
) = Reminder(kind, since.on(zone), at.on(zone))

/** The moment this is on the clock of [zone]. */
internal fun LocalDateTime.on(zone: ZoneId = nicosia): Instant = atZone(zone).toInstant()

/** The log of a phone on the clock of [zone], as its database gives it. */
internal fun bookOf(
    entries: List<Entry>,
    zone: ZoneId = nicosia,
) = Logbook(entries, entries.associate { it.id to it.at.on(zone) })
