package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.feeding.BottleMilk
import com.alezenonos.nestbaby.feeding.milksUsed
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.quicklog.lastBottle
import com.alezenonos.nestbaby.quicklog.usualAmounts
import com.alezenonos.nestbaby.ui.theme.FeedTint
import java.time.LocalDateTime

private const val DEFAULT_BOTTLE_ML = 70

/**
 * Logs a bottle: amount, typed or with a stepper and the family's usual amounts, when, the milk, picked from one
 * list on a screen of its own ([MilkPicker]), and an optional note. A new bottle starts on the last amount and
 * milk logged in [book]. With [initial] it edits that bottle instead, keeping its id and author.
 */
@Composable
internal fun BottleScreen(
    initial: Entry.Bottle?,
    now: LocalDateTime,
    book: Logbook,
    onBack: () -> Unit,
    onSave: (Entry.Bottle) -> Unit,
) {
    val before = initial ?: book.lastBottle()
    var milk by rememberSaveable { mutableStateOf(before?.milk ?: Milk.FORMULA) }
    var brand by rememberSaveable { mutableStateOf(before?.brand.orEmpty()) }
    var variation by rememberSaveable { mutableStateOf(before?.variation.orEmpty()) }
    // Nothing to go by yet: the milk has to be looked at once.
    var choosing by rememberSaveable { mutableStateOf(before == null) }
    var amount by rememberSaveable { mutableIntStateOf(startAmount(initial, before)) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    val save = {
        val bottle = initial ?: Entry.Bottle(at, YOU, amount, milk)
        onSave(
            bottle.copy(
                at = at,
                millilitres = amount,
                milk = milk,
                note = note,
                brand = brand,
                variation = variation,
            ),
        )
    }
    if (choosing) {
        val used = remember(book) { book.milksUsed() }
        MilkPicker(used, onBack = { choosing = false }) { picked ->
            milk = picked.milk
            brand = picked.brand
            variation = picked.variation
            choosing = false
        }
        return
    }
    val title = if (initial == null) "Bottle" else "Edit bottle"
    FormScreen(
        title,
        onBack,
        bottom = { SaveButton(enabled = isBottleAmount(amount, initial?.millilitres), onClick = save) },
    ) {
        val today = now.toLocalDate()
        val usual = remember(book, today, milk) { book.usualAmounts(today, milk) }
        BottleAmount(amount, initial?.millilitres, usual) { amount = it }
        WhenRow(at, now, onChange = { at = it })
        SectionLabel("Milk")
        MilkCard(BottleMilk(milk, brand, variation).name) { choosing = true }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// A bottle brought in without an amount has 0 ml: no amount to start the next one with.
private fun startAmount(
    initial: Entry.Bottle?,
    last: Entry.Bottle?,
): Int = initial?.millilitres ?: last?.millilitres?.takeIf { it > 0 } ?: DEFAULT_BOTTLE_ML

/** The bottle's milk by its whole [name], and the way to another one. */
@Composable
private fun MilkCard(
    name: String,
    onChange: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Change", onClick = onChange)) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(R.drawable.ic_bottle, FeedTint)
            Text(name, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("Change", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
        }
    }
}
