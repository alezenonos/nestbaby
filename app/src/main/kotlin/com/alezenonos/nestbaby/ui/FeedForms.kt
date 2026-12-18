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
import com.alezenonos.nestbaby.feeding.search
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.START_GRAMS
import com.alezenonos.nestbaby.logbook.START_MINUTES
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.stepGrams
import com.alezenonos.nestbaby.logbook.stepMinutes
import java.time.LocalDateTime

private const val FOOD_SUGGESTIONS = 6
private val allSolids = FoodCatalogue.solids.values.flatten()

/** Logs a breastfeed afterwards, by hand: side, minutes and when it started. With [initial] it edits it. */
@Composable
internal fun BreastfeedScreen(
    initial: Entry.Breastfeed?,
    now: LocalDateTime,
    onBack: () -> Unit,
    onSave: (Entry.Breastfeed) -> Unit,
) {
    var side by rememberSaveable { mutableStateOf(initial?.side ?: Side.LEFT) }
    var minutes by rememberSaveable { mutableIntStateOf(initial?.minutes ?: START_MINUTES) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    FormScreen(
        if (initial == null) "Breastfeed" else "Edit breastfeed",
        onBack,
        bottom = {
            SaveButton {
                val feed = initial ?: Entry.Breastfeed(at, YOU, side, minutes)
                onSave(feed.copy(at = at, side = side, minutes = minutes))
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

/** Logs solids: a food (from the pick-list or typed) and grams. With [initial] it edits it. */
@Composable
internal fun SolidsScreen(
    initial: Entry.Solids?,
    now: LocalDateTime,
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
        OutlinedTextField(
            value = food,
            onValueChange = { food = it },
            label = { Text("Search or type a food") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            allSolids.search(food).take(FOOD_SUGGESTIONS).forEach { option ->
                FilterChip(
                    selected = option.name == food,
                    onClick = { food = option.name },
                    label = { Text(option.name) },
                )
            }
        }
        SectionLabel("Amount")
        Stepper("$grams g") { up -> grams = stepGrams(grams, up) }
        WhenRow(at, now, onChange = { at = it })
    }
}
