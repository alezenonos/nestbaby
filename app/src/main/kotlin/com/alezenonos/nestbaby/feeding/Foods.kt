package com.alezenonos.nestbaby.feeding

// Not the comma of a number, as in "1,5 spoons".
private val betweenFoods = Regex("(?<!\\d),|,(?!\\d)")

/** The foods of a meal, which an entry keeps as one text with commas between them: "Egg, Yogurt". */
fun foodsIn(text: String): List<String> = text.split(betweenFoods).distinctNames()

/**
 * The text an entry keeps for the [picked] foods and those still being [typed]. A meal whose foods were not
 * touched keeps the text it had [before].
 */
fun foodText(
    picked: List<String>,
    typed: String,
    before: String = "",
): String {
    val foods = (picked + foodsIn(typed)).distinctNames()
    return if (foods == foodsIn(before)) before else foods.joinToString(", ")
}

/**
 * What stays in the search field after a tap on [food]: nothing when it was what [typed] searched for, among
 * the [listed] foods too, else what was typed, which may be a food of its own.
 */
fun typedAfter(
    food: String,
    typed: String,
    listed: List<FoodOption>,
): String {
    val found = findFoods(typed, listOf(food), listed).any { sameName(it.name, food) }
    return if (found) "" else typed
}

/** These picked foods after a tap on [food]: added, or taken away when it was picked already. */
fun List<String>.toggled(food: String): List<String> =
    if (hasFood(food)) filterNot { it.foldForSearch() == food.foldForSearch() } else this + food

/** Whether [food] is among these, whatever the case or accents. */
fun List<String>.hasFood(food: String): Boolean = any { it.foldForSearch() == food.foldForSearch() }

/**
 * The foods to offer while [typed] is searched for: up to [limit] as [findNames] finds them, after any of the
 * [picked] ones that leaves out, so what was picked stays in sight. The family's [used] ones come before the
 * [listed]. Once a whole name is typed the other foods follow it, so another can still be tapped.
 */
fun foodChoices(
    picked: List<String>,
    typed: String,
    used: List<String>,
    listed: List<FoodOption>,
    limit: Int,
): List<String> {
    val all = findFoods("", used, listed)
    val found = findFoods(typed, used, listed) + if (all.any { sameName(it.name, typed) }) all else emptyList()
    val offered = found.map { it.name }.distinctNames().take(limit)
    return picked.filterNot { offered.hasFood(it) } + offered
}

/**
 * The one food [typed] to add as a new one; null when it is among the [used] or [listed] foods already, under
 * any of their names.
 */
fun newFood(
    typed: String,
    used: List<String>,
    listed: List<FoodOption>,
): String? = foodsIn(typed).singleOrNull()?.takeIf { isNewName(it, used + listed.flatMap { food -> food.names }) }

/** The [used] foods, then the [listed] ones, that match [query], as [findNames] finds them. */
internal fun findFoods(
    query: String,
    used: List<String>,
    listed: List<FoodOption>,
): List<FoodOption> {
    // A food used before is still found by the other names the list has for it.
    val known = listed.associateBy { it.name.bare() }
    val own = used.map { name -> known[name.bare()]?.copy(name = name) ?: FoodOption("", name) }
    return findNames(query, own, listed) { it.names }
}
