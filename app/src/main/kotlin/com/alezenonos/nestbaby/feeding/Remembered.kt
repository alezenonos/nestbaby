package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook

/**
 * The foods logged as solids, newest first, each once; a meal of several gives each of them. What the family
 * typed comes back from their own entries, which already sync to both phones, so it needs no list of its own.
 */
fun Logbook.foodsUsed(): List<String> =
    entries
        .filterIsInstance<Entry.Solids>()
        .flatMap { foodsIn(it.food) }
        .distinctNames()

internal fun List<String>.distinctNames(): List<String> =
    map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.foldForSearch() }
