package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.feeding.FoodCatalogue
import com.alezenonos.nestbaby.feeding.closeFood
import com.alezenonos.nestbaby.feeding.corrected
import com.alezenonos.nestbaby.feeding.foodChoices
import com.alezenonos.nestbaby.feeding.hasFood
import com.alezenonos.nestbaby.feeding.newFood

private const val FOODS = 12
internal val allSolids = FoodCatalogue.solids.values.flatten()

/** Where a food is searched for or typed; it stays above the foods that scroll and change under it. */
@Composable
internal fun FoodSearch(
    typed: String,
    onType: (String) -> Unit,
) {
    OutlinedTextField(
        value = typed,
        onValueChange = onType,
        label = { Text("Search or type a food") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
    )
}

/**
 * The foods of a meal as chips, the [picked] ones selected: those that match what is [typed], the [used] ones
 * first. [onTap] picks a food or takes it back; [onAdd] picks one that is not there yet. Typing brings them
 * back into sight.
 */
@Composable
internal fun FoodsField(
    picked: List<String>,
    typed: String,
    used: List<String>,
    onAdd: (String) -> Unit,
    onTap: (String) -> Unit,
) {
    val choices = remember(picked, typed, used) { foodChoices(picked, typed, used, allSolids, FOODS) }
    val new = remember(typed, picked, used) { newFood(typed, picked + used, allSolids) }
    val sight = remember { BringIntoViewRequester() }
    LaunchedEffect(typed) { if (typed.isNotEmpty()) sight.bringIntoView() }
    Column(
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(sight),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (choices.isNotEmpty()) {
            SectionLabel(if (used.isEmpty()) "Foods, tap all that apply" else "Your foods, tap all that apply")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEach { name ->
                FilterChip(
                    selected = picked.hasFood(name),
                    onClick = { onTap(name) },
                    label = { Text(name, fontSize = 15.sp) },
                )
            }
        }
        new?.let { food -> AddNew("Add “$food” as a new food") { onAdd(food) } }
    }
}

/**
 * Saves a meal with the foods still [typed]. One of them that is near a food already [known] or listed is asked
 * about first; [onSave] gets what was typed, with the answers taken in.
 */
@Composable
internal fun SaveFoods(
    typed: String,
    known: List<String>,
    enabled: Boolean,
    onSave: (String) -> Unit,
) {
    // What the answers so far made of the typed foods, and those to keep as they are; null while nothing is asked.
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    var kept by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val saveOrAsk = { text: String ->
        asking = text.takeIf { closeFood(it, kept, known, allSolids) != null }
        if (asking == null) onSave(text)
    }
    SaveButton(enabled = enabled) {
        kept = emptyList()
        saveOrAsk(typed)
    }
    val text = asking ?: return
    val (written, meant) = closeFood(text, kept, known, allSolids) ?: return
    DidYouMean(
        written,
        meant,
        onDismiss = { asking = null },
        onKeep = {
            kept = kept + written
            saveOrAsk(text)
        },
        onMeant = { saveOrAsk(corrected(text, written, meant)) },
    )
}

/** Asks whether a typed food, as [written], is the one already there that it is near to. */
@Composable
internal fun DidYouMean(
    written: String,
    meant: String,
    onDismiss: () -> Unit,
    onKeep: () -> Unit,
    onMeant: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text("Did you mean $meant?", fontSize = 16.sp) },
        confirmButton = { TextButton(onClick = onMeant) { Text("Yes, $meant") } },
        dismissButton = { TextButton(onClick = onKeep) { Text("No, keep “$written”") } },
    )
}
