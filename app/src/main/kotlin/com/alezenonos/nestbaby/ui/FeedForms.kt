package com.alezenonos.nestbaby.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.alezenonos.nestbaby.feeding.foodText
import com.alezenonos.nestbaby.feeding.foodsBefore
import com.alezenonos.nestbaby.feeding.foodsIn
import com.alezenonos.nestbaby.feeding.foodsUsed
import com.alezenonos.nestbaby.feeding.forMeal
import com.alezenonos.nestbaby.feeding.toggled
import com.alezenonos.nestbaby.feeding.typedAfter
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.MAX_MINUTES
import com.alezenonos.nestbaby.logbook.Portion
import com.alezenonos.nestbaby.logbook.START_MINUTES
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.edited
import com.alezenonos.nestbaby.logbook.minutesIn
import com.alezenonos.nestbaby.logbook.passed
import com.alezenonos.nestbaby.logbook.stepGrams
import com.alezenonos.nestbaby.logbook.stepMinutes
import java.time.LocalDateTime

/**
 * Logs a breastfeed afterwards, by hand: side, minutes and when it started. With [initial] it edits it; for a
 * side still being timed it sets when it ended, the minutes starting at the time it has run so far, which
 * [book] knows.
 */
@Composable
internal fun BreastfeedScreen(
    initial: Entry.Breastfeed?,
    now: LocalDateTime,
    book: Logbook,
    onBack: () -> Unit,
    onSave: (Entry.Breastfeed) -> Unit,
) {
    val running = initial?.running == true
    var side by rememberSaveable { mutableStateOf(initial?.side ?: Side.LEFT) }
    var minutes by rememberSaveable {
        val soFar = initial?.let { minutesIn(book.passed(it, now)).coerceAtMost(MAX_MINUTES) }
        mutableIntStateOf(initial?.minutes ?: soFar ?: START_MINUTES)
    }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    FormScreen(
        when {
            initial == null -> "Breastfeed"
            running -> "Set the end time"
            else -> "Edit breastfeed"
        },
        onBack,
        bottom = {
            SaveButton {
                val feed = initial ?: Entry.Breastfeed(at, YOU, side, minutes)
                onSave(book.edited(feed, at, side, minutes))
            }
        },
    ) {
        SectionLabel("Side")
        Choices(Side.entries.map { it to it.label.replaceFirstChar { c -> c.uppercase() } }, side) { side = it }
        SectionLabel("How long")
        // A side brought in without a length has 0 minutes; one started just now has none yet.
        val length = if (minutes == 0 && initial?.minutes == 0) "Not recorded" else "$minutes min"
        Stepper(length) { up -> minutes = stepMinutes(minutes, up) }
        WhenRow(at, now, onChange = { at = it })
    }
}

/**
 * Logs solids: one or more foods, tapped or typed, are all it needs, with an optional rough size. Grams wait
 * under "More detail", open when the entry already has them. Foods logged before, in the [shown] log,
 * are offered first, under the baby's allergies. Each picked food can say how it went down, and a typed food near
 * one already there is asked about before it is saved. With [initial] it edits it.
 */
@Composable
internal fun SolidsScreen(
    initial: Entry.Solids?,
    shown: Shown,
    onBack: () -> Unit,
    onSave: (Entry.Solids) -> Unit,
) {
    val (now, book) = shown
    var picked by rememberSaveable { mutableStateOf(foodsIn(initial?.food.orEmpty())) }
    var typed by rememberSaveable { mutableStateOf("") }
    val food = foodText(picked, typed, before = initial?.food.orEmpty())
    var marks by rememberSaveable { mutableStateOf(initial?.marks.orEmpty()) }
    var size by rememberSaveable { mutableStateOf(initial?.size) }
    var grams by rememberSaveable { mutableStateOf(initial?.grams) }
    var detailed by rememberSaveable { mutableStateOf(initial?.grams != null) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    val used = remember(book) { book.foodsUsed() }
    FormScreen(
        if (initial == null) "Solids" else "Edit solids",
        onBack,
        bottom = {
            SaveFoods(typed, picked + used, enabled = food.isNotBlank() || initial?.food == "") { settled ->
                val solids = initial ?: Entry.Solids(at, YOU, food)
                val foods = foodText(picked, settled, before = initial?.food.orEmpty())
                onSave(solids.copy(at = at, food = foods, size = size, grams = grams, marks = marks.forMeal(foods)))
            }
        },
        top = { FoodSearch(typed) { typed = it } },
    ) {
        AllergyLine(shown.health)
        val add = { new: String ->
            picked = picked + new
            typed = ""
        }
        FoodsField(picked, typed, used, onAdd = add) {
            picked = picked.toggled(it)
            typed = typedAfter(it, typed, allSolids)
        }
        val before = remember(book, at) { book.foodsBefore(at, except = initial?.id) }
        FoodMarks(picked, before, marks) { marks = it }
        SectionLabel("How much (optional)")
        OptionalChoices(Portion.entries.map { it to it.label.capitalised() }, size) { size = it }
        WhenRow(at, now, onChange = { at = it })
        if (detailed) {
            Weight(grams) { grams = it }
        } else {
            TextButton(onClick = { detailed = true }) { Text("More detail") }
        }
    }
}

/** The grams of a solid food, for a parent who weighed it; null until they do. */
@Composable
internal fun Weight(
    grams: Int?,
    onGrams: (Int?) -> Unit,
) {
    SectionLabel("Weight (optional)")
    Stepper(grams?.let { "$it g" } ?: "Not weighed") { up -> onGrams(stepGrams(grams, up)) }
}
