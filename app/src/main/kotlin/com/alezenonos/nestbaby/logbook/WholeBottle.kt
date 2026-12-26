package com.alezenonos.nestbaby.logbook

// An import brings in a bottle of both milks as two entries of one moment; the breast milk counts for both.
internal fun Logbook.isRestOfABottle(bottle: Entry.Bottle) =
    bottle.imported &&
        bottle.milk == Milk.FORMULA &&
        entries.any {
            it is Entry.Bottle && it.imported && it.milk == Milk.EXPRESSED && momentOf(it) == momentOf(bottle)
        }

/** All of the bottle that [bottle] counts for: itself, and the formula an import brought in with it. */
internal fun Logbook.wholeBottle(bottle: Entry.Bottle): List<Entry.Bottle> {
    val mixed = bottle.imported && bottle.milk == Milk.EXPRESSED
    val sameMoment = entries.filterIsInstance<Entry.Bottle>().filter { momentOf(it) == momentOf(bottle) }
    return listOf(bottle) + if (mixed) sameMoment.filter(::isRestOfABottle) else emptyList()
}
