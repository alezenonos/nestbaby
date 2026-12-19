package com.alezenonos.nestbaby.reminders

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** The time on the phone's clock in [zone] at [epochMillis], as entries and reminders are kept. */
fun phoneTime(
    epochMillis: Long,
    zone: ZoneId,
): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zone)
