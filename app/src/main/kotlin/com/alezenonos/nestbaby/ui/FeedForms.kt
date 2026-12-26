package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.feeding.FoodCatalogue
import com.alezenonos.nestbaby.feeding.brandsUsed
import com.alezenonos.nestbaby.feeding.foodChoices
import com.alezenonos.nestbaby.feeding.foodText
import com.alezenonos.nestbaby.feeding.foodsBefore
import com.alezenonos.nestbaby.feeding.foodsIn
import com.alezenonos.nestbaby.feeding.foodsUsed
import com.alezenonos.nestbaby.feeding.forMeal
import com.alezenonos.nestbaby.feeding.hasFood
import com.alezenonos.nestbaby.feeding.suggest
import com.alezenonos.nestbaby.feeding.toggled
import com.alezenonos.nestbaby.feeding.typedAfter
import com.alezenonos.nestbaby.feeding.variationFor
import com.alezenonos.nestbaby.feeding.variationsUsed
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.MAX_MINUTES
import com.alezenonos.nestbaby.logbook.Portion
import com.alezenonos.nestbaby.logbook.START_MINUTES
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.edited
import com.alezenonos.nestbaby.logbook.minutesBetween
import com.alezenonos.nestbaby.logbook.stepGrams
import com.alezenonos.nestbaby.logbook.stepMinutes
import java.time.LocalDateTime

private const val SUGGESTIONS = 8
private const val FOODS = 12
private val allSolids = FoodCatalogue.solids.values.flatten()

/**
 * Logs a breastfeed afterwards, by hand: side, minutes and when it started. With [initial] it edits it; for a
 * side still being timed it sets when it ended, the minutes starting at the time it has run so far.
 */
@Composable
internal fun BreastfeedScreen(
    initial: Entry.Breastfeed?,
    now: LocalDateTime,
    onBack: () -> Unit,
    onSave: (Entry.Breastfeed) -> Unit,
) {
    val running = initial?.running == true
    var side by rememberSaveable { mutableStateOf(initial?.side ?: Side.LEFT) }
    var minutes by rememberSaveable {
        val soFar = initial?.let { minutesBetween(it.at, now).coerceAtMost(MAX_MINUTES) }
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
                onSave(feed.edited(at, side, minutes))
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
 * are offered first, under the baby's allergies. Each picked food can say how it went down. With [initial] it
 * edits it.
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
    FormScreen(
        if (initial == null) "Solids" else "Edit solids",
        onBack,
        bottom = {
            SaveButton(enabled = food.isNotBlank() || initial?.food == "") {
                val solids = initial ?: Entry.Solids(at, YOU, food)
                onSave(solids.copy(at = at, food = food, size = size, grams = grams, marks = marks.forMeal(food)))
            }
        },
    ) {
        AllergyLine(shown.health)
        val onAdd = {
            picked = foodsIn(foodText(picked, typed))
            typed = ""
        }
        FoodsField(
            picked,
            typed,
            book,
            FoodTaps({ typed = it }, onAdd) {
                picked = picked.toggled(it)
                typed = typedAfter(it, typed, allSolids)
            },
        )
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

/** What the foods of a meal do: typing one, adding what was typed, and picking a food or taking it back ([onTap]). */
private class FoodTaps(
    val onType: (String) -> Unit,
    val onAdd: () -> Unit,
    val onTap: (String) -> Unit,
)

/**
 * The foods of a meal as chips, the [picked] ones selected, over a field to search for or type another
 * ([typed]). Foods logged before, in [book], come first.
 */
@Composable
private fun FoodsField(
    picked: List<String>,
    typed: String,
    book: Logbook,
    taps: FoodTaps,
) {
    val used = remember(book) { book.foodsUsed() }
    SectionLabel(if (used.isEmpty()) "Foods, tap all that apply" else "Your foods, tap all that apply")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        foodChoices(picked, typed, used, allSolids, FOODS).forEach { name ->
            FilterChip(
                selected = picked.hasFood(name),
                onClick = { taps.onTap(name) },
                label = { Text(name, fontSize = 15.sp) },
            )
        }
    }
    OutlinedTextField(
        value = typed,
        onValueChange = taps.onType,
        label = { Text("Search or type another food") },
        singleLine = true,
        trailingIcon = { if (typed.isNotBlank()) TextButton(onClick = taps.onAdd) { Text("Add") } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions { taps.onAdd() },
        modifier = Modifier.fillMaxWidth(),
    )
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

/**
 * A text field under chips that fill it in: [suggestions] for what is typed so far, clear of the keyboard. Typing
 * calls [onValue]; a tapped chip calls [onPick], which is [onValue] unless told apart.
 */
@Composable
internal fun PickField(
    label: String,
    value: String,
    suggestions: List<String>,
    onPick: ((String) -> Unit)? = null,
    onValue: (String) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        suggestions.forEach { name ->
            FilterChip(selected = name == value, onClick = { (onPick ?: onValue)(name) }, label = { Text(name) })
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The brand and variation part of the bottle form, shown for formula. Brands and variations logged
 * before, in [book], come first. A different brand, picked or typed, clears the variation ([variationFor]).
 */
@Composable
internal fun FormulaPicker(
    brand: String,
    variation: String,
    book: Logbook,
    onChange: (brand: String, variation: String) -> Unit,
) {
    SectionLabel("Brand")
    val brands = suggest(brand, book.brandsUsed(), allBrands, SUGGESTIONS)
    val change = { next: String -> onChange(next, variationFor(next, brand, variation)) }
    PickField("Search or type a brand", brand, brands, onPick = change, onValue = change)
    if (brand.isNotBlank()) {
        SectionLabel("Variation")
        val listed = FoodCatalogue.variationsOf(brand)
        val variations = suggest(variation, book.variationsUsed(brand), listed, SUGGESTIONS)
        PickField("Search or type a variation", variation, variations) { onChange(brand, it) }
    }
}

private val allBrands = FoodCatalogue.formulaBrands.map { it.option }
