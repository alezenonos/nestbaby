package com.alezenonos.nestbaby.ui.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.family.babyProblem
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.ui.DateDialog
import com.alezenonos.nestbaby.ui.SectionLabel
import com.alezenonos.nestbaby.ui.account.Message
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate

/** A parent corrects the baby's name and birth date, starting from the current ones. */
@Composable
internal fun BabyDialog(
    currentName: String,
    currentBorn: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (name: String, born: LocalDate) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(currentName) }
    var born by rememberSaveable { mutableStateOf(currentBorn) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val problem = babyProblem(name, born, today)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your baby") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionLabel("Birth date")
                    OutlinedButton(onClick = { picking = true }) { Text(dateText(born), fontSize = 16.sp) }
                }
                Text(
                    "The age and the growth chart follow the birth date. Everyone in the family sees the change.",
                    color = Muted,
                    fontSize = 13.sp,
                )
                Message(problem)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, born) }, enabled = problem == null) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (picking) {
        DateDialog(born, LocalDate.MIN..today, confirm = "Done", onDismiss = { picking = false }) {
            born = it
            picking = false
        }
    }
}
