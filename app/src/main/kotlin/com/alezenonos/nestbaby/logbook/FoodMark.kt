package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.Serializable

/** The longest note about a reaction. */
const val REACTION_LIMIT = 300

/** How a food went down, with the [label] a parent picks it by. */
enum class Taste(
    val label: String,
) {
    LOVED("Loved it"),
    OK("OK"),
    NOT_KEEN("Not keen"),
}

/**
 * What was noted about one [food] of a meal: how it went down, and what somebody saw when the baby had a
 * [reaction], in their own words. Null is no reaction; blank is one without words.
 */
data class FoodMark(
    val food: String,
    val taste: Taste? = null,
    val reaction: String? = null,
) : Serializable {
    /** The mark in words, empty when nothing was marked. */
    val text: String
        get() {
            val seen = reaction?.let { if (it.isBlank()) HAD_REACTION else "$HAD_REACTION: $it" }
            return listOfNotNull(taste?.label, seen).joinToString(" · ")
        }

    private companion object {
        private const val serialVersionUID = 1L
        private const val HAD_REACTION = "Had a reaction"
    }
}

/** Saves the [marks] of a meal, or nothing when there are none. */
internal fun JsonObjectBuilder.putMarks(marks: List<FoodMark>) {
    if (marks.isEmpty()) return
    putJsonArray(MARKS) {
        marks.forEach { mark ->
            addJsonObject {
                put("food", mark.food)
                putWord("taste", mark.taste)
                mark.reaction?.let { put("reaction", it) }
            }
        }
    }
}

/** The marks of a saved meal, none when it was saved without. */
internal fun JsonObject.toMarks(): List<FoodMark> =
    this[MARKS]?.jsonArray.orEmpty().map { it.jsonObject }.map { mark ->
        val reaction = mark["reaction"]?.let { mark.text("reaction") }
        FoodMark(mark.text("food"), mark.enumOrNull<Taste>("taste"), reaction)
    }

private const val MARKS = "marks"
