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
    val found = typed.foldForSearch() in food.foldForSearch() || listed.search(typed).any { it.name == food }
    return if (found) "" else typed
}

/** These picked foods after a tap on [food]: added, or taken away when it was picked already. */
fun List<String>.toggled(food: String): List<String> =
    if (hasFood(food)) filterNot { it.foldForSearch() == food.foldForSearch() } else this + food

/** Whether [food] is among these, whatever the case or accents. */
fun List<String>.hasFood(food: String): Boolean = any { it.foldForSearch() == food.foldForSearch() }

/**
 * The foods to offer while [typed] is searched for: up to [limit] as [suggest] finds them, after any of the
 * [picked] ones it would leave out, so what was picked stays in sight.
 */
fun foodChoices(
    picked: List<String>,
    typed: String,
    used: List<String>,
    listed: List<FoodOption>,
    limit: Int,
): List<String> {
    val found = suggest(typed, used, listed, limit)
    return picked.filterNot { found.hasFood(it) } + found
}
