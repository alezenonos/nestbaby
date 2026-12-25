package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk

// What the family typed before comes back from their own logged entries, which already sync to both
// phones, so a remembered item needs no list of its own. Each list is newest first, each name once.

/** The foods logged as solids; a meal of several gives each of them. */
fun Logbook.foodsUsed(): List<String> =
    entries
        .filterIsInstance<Entry.Solids>()
        .flatMap { foodsIn(it.food) }
        .distinctNames()

/** The formula brands logged on bottles. */
fun Logbook.brandsUsed(): List<String> = formulaBottles().map { it.brand }.distinctNames()

/** The variations logged with [brand], whatever the case of its name. */
fun Logbook.variationsUsed(brand: String): List<String> =
    formulaBottles()
        .filter { it.brand.foldForSearch() == brand.foldForSearch() }
        .map { it.variation }
        .distinctNames()

/** The brand and variation of the newest formula bottle that named a brand, to start the next one with. */
fun Logbook.lastFormula(): Pair<String, String>? = formulaBottles().firstOrNull()?.let { it.brand to it.variation }

/**
 * The variation to keep when the brand becomes [brand]: [variation] while it is still [before] (whatever the
 * case or accents), else blank, so a variation never stays with a brand it does not belong to.
 */
fun variationFor(
    brand: String,
    before: String,
    variation: String,
): String = if (brand.foldForSearch() == before.foldForSearch()) variation else ""

/**
 * Up to [limit] names to offer for [query]: those in [used] first, then the [listed] options, both kept
 * to those matching the query as [search] does, and each name only once. A query that already is one of
 * the names was picked: the matching names stay first and the others follow, so the pick can change.
 */
fun suggest(
    query: String,
    used: List<String>,
    listed: List<FoodOption>,
    limit: Int,
): List<String> {
    val needle = query.foldForSearch()
    val matching = used.filter { needle in it.foldForSearch() } + listed.search(query).map { it.name }
    val all = used + listed.map { it.name }
    val picked = all.any { it.foldForSearch() == needle }
    return (if (picked) matching + all else matching).distinctNames().take(limit)
}

private fun Logbook.formulaBottles(): List<Entry.Bottle> =
    entries.filterIsInstance<Entry.Bottle>().filter { it.milk == Milk.FORMULA && it.brand.isNotBlank() }

internal fun List<String>.distinctNames(): List<String> =
    map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.foldForSearch() }
