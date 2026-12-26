package com.alezenonos.nestbaby.ui.family

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.BornEarly
import com.alezenonos.nestbaby.logbook.EARLY_CAVEAT
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.DateDialog
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.SectionLabel
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate

/**
 * The due date of a baby [born] early, with what it changes; [saved] is the one there is already. Save stays off
 * until the two dates make sense together. [onSave] gets null when the parent takes the date out.
 */
@Composable
internal fun BornEarlyScreen(
    born: LocalDate,
    saved: LocalDate?,
    onBack: () -> Unit,
    onSave: (LocalDate?) -> Unit,
) {
    var due by rememberSaveable { mutableStateOf(saved) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val early = due?.let { BornEarly(born, it) }
    FormScreen(
        "Born early",
        onBack,
        bottom = {
            SaveButton(enabled = early != null && early.problem == null) { onSave(due) }
            if (saved != null) {
                TextButton(onClick = { onSave(null) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Remove the due date")
                }
            }
        },
    ) {
        SectionLabel("Due date")
        OutlinedButton(onClick = { picking = true }) {
            Text(due?.let(::dateText) ?: "Pick a date", fontSize = 16.sp)
        }
        early?.let {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(it.problem ?: it.effect, fontSize = 15.sp, modifier = Modifier.padding(14.dp))
            }
        }
        Text("The age on Today stays the real one, counted from the birth on ${dateText(born)}.", fontSize = 15.sp)
        Text(EARLY_CAVEAT, color = Muted, fontSize = 14.sp)
        Text("Guests see this date too: the growth chart they see needs it.", color = Muted, fontSize = 14.sp)
    }
    if (picking) {
        DateDialog(due ?: born, born..LocalDate.MAX, confirm = "Done", onDismiss = { picking = false }) {
            due = it
            picking = false
        }
    }
}
