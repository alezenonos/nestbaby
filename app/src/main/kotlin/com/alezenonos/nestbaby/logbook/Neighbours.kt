package com.alezenonos.nestbaby.logbook

/** The entries of [book] by when they were, so that asking what goes with one looks at a few and not the whole log. */
internal class Neighbours(
    book: Logbook,
) {
    /** The timed sides by the time they ended, newest first. */
    val sidesByEnd =
        book.entries
            .filterIsInstance<Entry.Breastfeed>()
            .filter { it.ended != null }
            .groupBy { it.ended }

    /** The bottles an import brought in, by their moment. */
    val importedByMoment =
        book.entries
            .filterIsInstance<Entry.Bottle>()
            .filter { it.imported }
            .groupBy { book.momentOf(it) }
}
