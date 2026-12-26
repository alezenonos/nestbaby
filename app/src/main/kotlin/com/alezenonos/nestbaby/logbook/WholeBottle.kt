package com.alezenonos.nestbaby.logbook

// An import brings in a bottle of both milks as two entries of one moment; the breast milk counts for both.
internal fun Logbook.isRestOfABottle(bottle: Entry.Bottle) =
    bottle.imported && bottle.milk == Milk.FORMULA && partsOf(bottle).any { it.milk == Milk.EXPRESSED }

/** All of the bottle that [bottle] counts for: itself, and the formula an import brought in with it. */
internal fun Logbook.wholeBottle(bottle: Entry.Bottle): List<Entry.Bottle> {
    val mixed = bottle.imported && bottle.milk == Milk.EXPRESSED
    return listOf(bottle) + if (mixed) partsOf(bottle).filter { it.milk == Milk.FORMULA } else emptyList()
}

// Two bottles can be given at one moment, so the file's own word for which is which counts. Those brought in before
// the app kept that have only their moment.
private fun Logbook.partsOf(bottle: Entry.Bottle) =
    entries.filterIsInstance<Entry.Bottle>().filter {
        it.imported && it.event == bottle.event && momentOf(it) == momentOf(bottle)
    }
