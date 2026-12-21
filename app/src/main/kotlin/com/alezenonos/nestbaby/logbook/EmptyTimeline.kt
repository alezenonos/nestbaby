package com.alezenonos.nestbaby.logbook

/**
 * What the Timeline says when it has nothing to show under [filter] (null for all entries): what is
 * missing and how to add it.
 */
fun emptyTimelineText(filter: Category?): String =
    when (filter) {
        null -> "Nothing logged yet. Tap + to log a feed, nappy or medicine."
        Category.FEED -> "No feeds yet. Tap + to log one."
        Category.NAPPY -> "No nappies yet. Tap + to log one."
        Category.HEALTH -> "No health entries yet. Tap + to log one."
    }
