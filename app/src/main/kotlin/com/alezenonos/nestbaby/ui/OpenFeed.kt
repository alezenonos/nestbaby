package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.firstSide
import com.alezenonos.nestbaby.logbook.passed
import java.time.Duration
import java.time.LocalDateTime

/**
 * A breastfeed side being timed ([side]), when the feed it belongs to [began], which is its first side's start, and
 * how long that feed has [run].
 */
internal data class OpenFeed(
    val side: Entry.Breastfeed,
    val began: LocalDateTime,
    val run: Duration,
)

/** The feed [side] belongs to in what is [shown]. */
internal fun openFeed(
    side: Entry.Breastfeed,
    shown: Shown,
): OpenFeed {
    val first = shown.book.firstSide(side)
    return OpenFeed(side, first.at, shown.book.passed(first, shown.now))
}
