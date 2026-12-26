package com.alezenonos.nestbaby.logbook

import java.time.Duration
import java.time.LocalDateTime

/**
 * A whole feed as Today's card tells it: when it began, how much it was and what. [amount] is null when nobody
 * noted it. [first] is its entry, or for a breastfeed that switched sides the first side.
 */
data class LastFeed(
    val first: Entry,
    val amount: String?,
    val kind: String,
) {
    val at: LocalDateTime get() = first.at
}

/** The newest feed that has ended, or null when there is none. A feed being timed has a card of its own. */
fun Logbook.lastFeed(): LastFeed? =
    entries.asSequence().filter(::isFeed).firstNotNullOfOrNull { feed ->
        when (feed) {
            is Entry.Breastfeed -> sidesFrom(feed).takeIf { sides -> sides.none { it.running } }?.let(::breastfeed)
            is Entry.Bottle -> bottle(wholeBottle(feed))
            is Entry.Solids -> LastFeed(feed, feed.eaten, feed.food.ifBlank { feed.title })
            else -> null
        }
    }

private fun bottle(parts: List<Entry.Bottle>): LastFeed {
    val millilitres = parts.sumOf { it.millilitres }
    val milks = parts.map { it.milk.label }.distinct()
    val kind = if (milks.size > 1) "${milks[0]} and ${milks[1].lowercase()}" else milks[0]
    return LastFeed(parts.first(), "$millilitres ml".takeIf { millilitres > 0 }, kind)
}

private fun breastfeed(sides: List<Entry.Breastfeed>): LastFeed {
    val minutes = sides.sumOf { it.minutes ?: 0 }
    val side = if (sides.size > 1) "both sides" else sides.first().side.label
    return LastFeed(sides.first(), "$minutes min".takeIf { minutes > 0 }, "Breastfeed, $side")
}

private val Entry.Solids.eaten get() = size?.label?.replaceFirstChar { it.uppercase() } ?: grams?.let { "$it g" }

/**
 * Every side of the feed that began with [first], which comes first (see [sideBefore]). Sides switched within
 * one second can both follow the same one, so each side is asked for all that follow it.
 */
private fun Logbook.sidesFrom(first: Entry.Breastfeed): List<Entry.Breastfeed> {
    val sides = mutableListOf(first)
    var asked = 0
    while (asked < sides.size) {
        val side = sides[asked++]
        sides +=
            entries.filterIsInstance<Entry.Breastfeed>().filter {
                it.at == side.ended && it !in sides && sideBefore(it)?.id == side.id
            }
    }
    return sides
}

/** How long ago a feed began at [at], "2 h 15 min" when that much has [passed]; null when it was before yesterday. */
fun agoText(
    at: LocalDateTime,
    now: LocalDateTime,
    passed: Duration,
): String? =
    gapText(passed.toMinutes().coerceAtLeast(0))
        .takeUnless { at.toLocalDate() < now.toLocalDate().minusDays(1) }

/** The time a feed began at [at], naming yesterday: without it, last night's "23:38" reads like tonight. */
fun feedTimeText(
    at: LocalDateTime,
    now: LocalDateTime,
): String {
    val time = "at ${timeText(at)}"
    return if (at.toLocalDate() == now.toLocalDate().minusDays(1)) "yesterday $time" else time
}
