package com.alezenonos.nestbaby.quicklog

import com.alezenonos.nestbaby.logbook.Entry

/** What the + sheet offers to log, in the order it lists them. [BREASTFEED] stands for the feed timer too. */
enum class LogKind(
    val label: String,
) {
    BREASTFEED("Breastfeed"),
    BOTTLE("Bottle"),
    SOLIDS("Solids"),
    NAPPY("Nappy"),
    MEDICINE("Medicine"),
    TEMPERATURE("Temperature"),
    VACCINE("Vaccine"),
    GROWTH("Growth"),
    MEMORY("Memory"),
}

/** The button of the + sheet this entry is logged with; null for a cream, logged from Today. */
val Entry.kind: LogKind?
    get() =
        when (this) {
            is Entry.Breastfeed -> LogKind.BREASTFEED
            is Entry.Bottle -> LogKind.BOTTLE
            is Entry.Solids -> LogKind.SOLIDS
            is Entry.Nappy -> LogKind.NAPPY
            is Entry.Medicine -> LogKind.MEDICINE
            is Entry.Temperature -> LogKind.TEMPERATURE
            is Entry.Vaccine -> LogKind.VACCINE
            is Entry.Growth -> LogKind.GROWTH
            is Entry.Cream -> null
        }
