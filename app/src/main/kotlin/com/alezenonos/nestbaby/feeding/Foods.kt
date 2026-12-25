package com.alezenonos.nestbaby.feeding

private const val BETWEEN_FOODS = ","

/** The foods of a meal, which an entry keeps as one text with commas between them: "Egg, Yogurt". */
fun foodsIn(text: String): List<String> = text.split(BETWEEN_FOODS).distinctNames()

/** The text an entry keeps for the [picked] foods and those still being [typed]. */
fun foodText(
    picked: List<String>,
    typed: String,
): String = (picked + foodsIn(typed)).distinctNames().joinToString("$BETWEEN_FOODS ")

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
