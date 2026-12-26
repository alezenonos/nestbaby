package com.alezenonos.nestbaby.reminders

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
) = Reminder(kind, since, at.atZone(zone).toInstant())
