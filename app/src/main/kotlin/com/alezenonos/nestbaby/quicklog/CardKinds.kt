package com.alezenonos.nestbaby.quicklog

import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Logbook
import java.time.LocalDate

/** The card on Today that counts what this logs; null for a memory, which is not part of the log. */
val LogKind.category: Category?
    get() =
        when (this) {
            LogKind.BREASTFEED, LogKind.BOTTLE, LogKind.SOLIDS -> Category.FEED
            LogKind.NAPPY -> Category.NAPPY
            LogKind.MEDICINE, LogKind.TEMPERATURE, LogKind.VACCINE, LogKind.GROWTH -> Category.HEALTH
            LogKind.MEMORY -> null
        }

/**
 * What the + on the [card] of a category offers, out of the kinds that are [on]: feeds with the one logged
 * most first (see [mostLogged]), the others in their usual order.
 */
fun Logbook.cardKinds(
    card: Category,
    today: LocalDate,
    on: Collection<LogKind>,
): List<LogKind> {
    val kinds = on.filter { it.category == card }
    return if (card == Category.FEED) mostLogged(today, kinds) else kinds
}
