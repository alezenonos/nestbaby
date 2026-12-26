package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk

/**
 * What a bottle can hold, as one pick: a [milk] and, for formula, the [brand] and [variation] its entry keeps.
 * The [aliases] are other names it is found by.
 */
data class BottleMilk(
    val milk: Milk,
    val brand: String = "",
    val variation: String = "",
    val aliases: List<String> = emptyList(),
) {
    /** Every name it is found by, its own first. */
    val names: List<String> get() = listOf(name) + aliases

    /** Its whole name, such as "Kendamil Organic" or "Expressed milk". */
    val name: String
        get() =
            when {
                milk != Milk.FORMULA -> milk.label
                brand.isBlank() -> "Formula, no brand"
                else -> "$brand $variation".trim()
            }
}

/** Every milk in the list: those without a brand, then each formula brand's variations. */
fun listedMilks(): List<BottleMilk> =
    listOf(
        BottleMilk(Milk.EXPRESSED, aliases = listOf("breast milk", "EBM", "pumped milk")),
        BottleMilk(Milk.COW, aliases = listOf("cow milk", "whole milk")),
        BottleMilk(Milk.GOAT, aliases = listOf("goat milk")),
        BottleMilk(Milk.OAT, aliases = listOf("oat milk")),
        BottleMilk(Milk.FORMULA),
    ) +
        FoodCatalogue.formulaBrands.flatMap { (brand, variations) ->
            variations
                .map { it.name }
                .ifEmpty { listOf("") }
                .map { variation ->
                    // "NouNou Comfort" too, so that it cannot be added next to "Frisolac Comfort".
                    val whole = brand.aliases.map { "$it $variation".trim() }
                    BottleMilk(Milk.FORMULA, brand.name, variation, (brand.aliases + whole).distinct())
                }
        }

/** The milks the family's bottles held, newest first, each once; one that is in the list as it is written there. */
fun Logbook.milksUsed(): List<BottleMilk> {
    val listed = listedMilks().associateBy { it.name.bare() }
    return entries
        .filterIsInstance<Entry.Bottle>()
        .map { BottleMilk(it.milk, it.brand, it.variation) }
        .distinctBy { it.name.bare() }
        .map { held -> listed[held.name.bare()] ?: held }
}

/** The milks to offer while [query] is searched for, the family's [used] ones before the listed. */
fun milkChoices(
    query: String,
    used: List<BottleMilk>,
): List<BottleMilk> = findNames(query, used, listedMilks()) { it.names }

/**
 * The formula to add for what was [typed]: null while it is too short or a name of a milk already there. A
 * listed brand at its start is kept as the brand, as the list writes it, and the rest as its variation.
 */
fun addableMilk(
    typed: String,
    used: List<BottleMilk>,
): BottleMilk? {
    if (!isNewName(typed, (used + listedMilks()).flatMap { it.names })) return null
    val words = typed.trim().split(Regex("\\s+"))
    val brands = FoodCatalogue.formulaBrands.associate { it.option.name.bare() to it.option.name }
    return words.indices.firstNotNullOfOrNull { last ->
        brands[words.take(last + 1).joinToString(" ").bare()]?.let { brand ->
            BottleMilk(Milk.FORMULA, brand, words.drop(last + 1).joinToString(" "))
        }
    } ?: BottleMilk(Milk.FORMULA, words.joinToString(" "))
}
