package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alezenonos.nestbaby.feeding.FoodCatalogue
import com.alezenonos.nestbaby.feeding.brandsUsed
import com.alezenonos.nestbaby.feeding.foldForSearch
import com.alezenonos.nestbaby.feeding.foodsUsed
import com.alezenonos.nestbaby.feeding.suggest
import com.alezenonos.nestbaby.feeding.variationsUsed
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.MAX_MINUTES
import com.alezenonos.nestbaby.logbook.START_GRAMS
import com.alezenonos.nestbaby.logbook.START_MINUTES
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.edited
import com.alezenonos.nestbaby.logbook.minutesBetween
import com.alezenonos.nestbaby.logbook.stepGrams
import com.alezenonos.nestbaby.logbook.stepMinutes
import java.time.LocalDateTime

private const val SUGGESTIONS = 8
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
        Stepper("$minutes min") { up -> minutes = stepMinutes(minutes, up) }
        WhenRow(at, now, onChange = { at = it })
    }
}

/**
 * Logs solids: a food (from the pick-list or typed) and grams. Foods logged before, in [book], are offered
 * first. With [initial] it edits it.
 */
@Composable
internal fun SolidsScreen(
    initial: Entry.Solids?,
    now: LocalDateTime,
    book: Logbook,
    onBack: () -> Unit,
    onSave: (Entry.Solids) -> Unit,
) {
    var food by rememberSaveable { mutableStateOf(initial?.food.orEmpty()) }
    var grams by rememberSaveable { mutableIntStateOf(initial?.grams ?: START_GRAMS) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    FormScreen(
        if (initial == null) "Solids" else "Edit solids",
        onBack,
        bottom = {
            SaveButton(enabled = food.isNotBlank()) {
                val solids = initial ?: Entry.Solids(at, YOU, food, grams)
                onSave(solids.copy(at = at, food = food.trim(), grams = grams))
            }
        },
    ) {
        SectionLabel("Food")
        PickField("Search or type a food", food, suggest(food, book.foodsUsed(), allSolids, SUGGESTIONS)) { food = it }
        SectionLabel("Amount")
        Stepper("$grams g") { up -> grams = stepGrams(grams, up) }
        WhenRow(at, now, onChange = { at = it })
    }
}

/**
 * A text field with chips under it that fill it in: [suggestions] for what is typed so far. Typing calls
 * [onValue]; a tapped chip calls [onPick], which is [onValue] unless told apart.
 */
@Composable
internal fun PickField(
    label: String,
    value: String,
    suggestions: List<String>,
    onPick: ((String) -> Unit)? = null,
    onValue: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        suggestions.forEach { name ->
            FilterChip(selected = name == value, onClick = { (onPick ?: onValue)(name) }, label = { Text(name) })
        }
    }
}

/**
 * The brand and variation part of the bottle form, shown for formula. Brands and variations logged
 * before, in [book], come first. Tapping another brand's chip clears the variation; typing does not, so
 * correcting a letter keeps it.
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
    val pick = { picked: String ->
        val sameBrand = picked.foldForSearch() == brand.foldForSearch()
        onChange(picked, if (sameBrand) variation else "")
    }
    PickField("Search or type a brand", brand, brands, onPick = pick) { typed -> onChange(typed, variation) }
    if (brand.isNotBlank()) {
        SectionLabel("Variation")
        val listed = FoodCatalogue.variationsOf(brand)
        val variations = suggest(variation, book.variationsUsed(brand), listed, SUGGESTIONS)
        PickField("Search or type a variation", variation, variations) { onChange(brand, it) }
    }
}

private val allBrands = FoodCatalogue.formulaBrands.map { it.option }
