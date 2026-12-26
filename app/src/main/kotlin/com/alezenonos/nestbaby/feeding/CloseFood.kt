package com.alezenonos.nestbaby.feeding

/**
 * The first food in [typed] that is probably another one spelled wrong or called by another name, and the
 * [used] or [listed] name it is near to; null when there is none. Those in [kept] were meant as they are.
 */
fun closeFood(
    typed: String,
    kept: List<String>,
    used: List<String>,
    listed: List<FoodOption>,
): Pair<String, String>? {
    val all = findFoods("", used, listed)
    return foodsIn(typed)
        .filterNot { food -> kept.hasFood(food) || all.any { sameName(it.name, food) } }
        .firstNotNullOfOrNull { food -> all.nearest(food)?.let { food to it } }
}

/** What was [typed], with the [food] in it called [meant] instead. */
fun corrected(
    typed: String,
    food: String,
    meant: String,
): String = foodsIn(typed).joinToString(", ") { if (it == food) meant else it }

/** The name nearest to [food] as a whole, when no more letters differ than a slip of the finger. */
private fun List<FoodOption>.nearest(food: String): String? {
    val text = food.words().joinToString(" ")
    return map { option -> option.name to option.spellings().minOf { editsBetween(text, it) } }
        .filter { (_, edits) -> edits <= forgiven(text.length) }
        .minByOrNull { (_, edits) -> edits }
        ?.first
}

/** All the ways to write its names; "Lentils (fakes)" is also "Lentils" and "fakes". */
private fun FoodOption.spellings(): List<String> = (names + name.split('(')).map { it.words().joinToString(" ") }
