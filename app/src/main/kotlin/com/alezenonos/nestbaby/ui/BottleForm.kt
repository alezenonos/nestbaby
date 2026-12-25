package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.feeding.lastFormula
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.quicklog.lastBottle
import com.alezenonos.nestbaby.quicklog.usualAmounts
import com.alezenonos.nestbaby.ui.theme.FeedTint
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDateTime

private const val DEFAULT_BOTTLE_ML = 70

/**
 * Logs a bottle: amount, typed or with a stepper and the family's usual amounts, when, milk, for formula its brand and
 * variation, and an optional note. A new bottle starts on the last amount and milk logged in [book], with the
 * milk folded into one line. With [initial] it edits that bottle instead, keeping its id and author.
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
    val last = if (initial == null) book.lastFormula() else null
    var brand by rememberSaveable { mutableStateOf(initial?.brand ?: last?.first.orEmpty()) }
    var variation by rememberSaveable { mutableStateOf(initial?.variation ?: last?.second.orEmpty()) }
    var amount by rememberSaveable { mutableIntStateOf(startAmount(initial, before)) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    val save = {
        val bottle = initial ?: Entry.Bottle(at, YOU, amount, milk)
        val formula = milk == Milk.FORMULA
        onSave(
            bottle.copy(
                at = at,
                millilitres = amount,
                milk = milk,
                note = note,
                brand = if (formula) brand.trim() else "",
                variation = if (formula && brand.isNotBlank()) variation.trim() else "",
            ),
        )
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
        // Nothing to go by yet: the milk has to be looked at once.
        FoldedMilk(milk, "$brand $variation", open = before == null) {
            Choices(Milk.entries.map { it to it.label }, milk) { milk = it }
            if (milk == Milk.FORMULA) {
                FormulaPicker(brand, variation, book) { pickedBrand, pickedVariation ->
                    brand = pickedBrand
                    variation = pickedVariation
                }
            }
        }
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

/** The [milk] and its [formula] in one line until "Change" opens the [choices]; [open] starts with them. */
@Composable
private fun FoldedMilk(
    milk: Milk,
    formula: String,
    open: Boolean,
    choices: @Composable () -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(open) }
    if (choosing) {
        choices()
    } else {
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(R.drawable.ic_bottle, FeedTint)
                Column(modifier = Modifier.weight(1f)) {
                    Text(milk.label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (milk == Milk.FORMULA && formula.isNotBlank()) {
                        Text(formula.trim(), fontSize = 14.sp, color = Muted)
                    }
                }
                TextButton(onClick = { choosing = true }) { Text("Change", fontSize = 15.sp) }
            }
        }
    }
}
