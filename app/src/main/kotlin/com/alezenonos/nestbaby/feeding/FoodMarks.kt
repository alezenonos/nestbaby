package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.FoodMark
import com.alezenonos.nestbaby.logbook.Logbook
import java.time.LocalDateTime

/** What was marked about [food], whatever the case or accents; an empty mark until something was. */
fun List<FoodMark>.of(food: String): FoodMark = firstOrNull { it.isOf(food) } ?: FoodMark(food)

/** These marks with [mark] in place of the one its food had. */
fun List<FoodMark>.with(mark: FoodMark): List<FoodMark> = filterNot { it.isOf(mark.food) } + mark

/** The marks a meal of [food] keeps: those that say something, for the foods it has, in their order. */
fun List<FoodMark>.forMeal(food: String): List<FoodMark> =
    foodsIn(food)
        .map { name -> of(name).let { it.copy(food = name, reaction = it.reaction?.trim()) } }
        .filter { it.taste != null || it.reaction != null }

/** The foods logged up to [at]; the entry with the id [except] does not count. */
fun Logbook.foodsBefore(
    at: LocalDateTime,
    except: String? = null,
): List<String> =
    entries
        .filterIsInstance<Entry.Solids>()
        .filter { it.at <= at && it.id != except }
        .flatMap { foodsIn(it.food) }
        .distinctNames()

/** The foods noted with a reaction in this meal but not in the one [before] the edit, nor in [allergies]. */
fun Entry.Solids.newReactions(
    before: Entry.Solids?,
    allergies: List<String>,
): List<String> {
    val known = before?.marks.orEmpty().reacted() + allergies
    return marks.reacted().filterNot { known.hasFood(it) }
}

private fun FoodMark.isOf(name: String) = food.foldForSearch() == name.foldForSearch()

private fun List<FoodMark>.reacted() = filter { it.reaction != null }.map { it.food }
