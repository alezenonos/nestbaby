package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.START_TENTHS
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.beforeBirth
import com.alezenonos.nestbaby.logbook.doseQuestion
import com.alezenonos.nestbaby.logbook.editedAmount
import com.alezenonos.nestbaby.logbook.medicineNames
import com.alezenonos.nestbaby.logbook.stepTemperature
import com.alezenonos.nestbaby.logbook.temperatureText
import com.alezenonos.nestbaby.logbook.vaccineNames
import java.time.LocalDateTime

/**
 * Logs a dose of medicine under the baby's allergies: name (names in the [shown] log offered first), amount
 * and unit, and the time given. The amount is saved exactly as typed; an unusual one is asked about first,
 * unless it is the one already logged. With [initial] it edits that dose.
 */
@Composable
internal fun MedicineScreen(
    initial: Entry.Medicine?,
    shown: Shown,
    onBack: () -> Unit,
    onSave: (Entry.Medicine) -> Unit,
) {
    val now = shown.now
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var typed by rememberSaveable { mutableStateOf(initial?.amount.orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(initial?.unit ?: DoseUnit.ML) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    val amount = editedAmount(typed, initial?.amount)
    val canSave = name.isNotBlank() && amount != null
    val question = amount?.let { doseQuestion(it, unit, initial) }
    var asking by rememberSaveable { mutableStateOf(false) }
    val save = {
        if (amount != null) {
            val dose = initial ?: Entry.Medicine(at, YOU, name, amount, unit)
            onSave(dose.copy(at = at, name = name.trim(), amount = amount, unit = unit))
        }
    }
    FormScreen(
        if (initial == null) "Medicine" else "Edit medicine",
        onBack,
        bottom = {
            SaveButton(enabled = canSave) { if (question == null) save() else asking = true }
        },
    ) {
        AllergyLine(shown.health)
        SectionLabel("Medicine")
        NameField("Name", name, shown.book.medicineNames()) { name = it }
        SectionLabel("Dose")
        // Over the amount, so the keyboard for it does not cover them.
        Choices(DoseUnit.entries.map { it to it.label }, unit) { unit = it }
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text("Amount") },
            singleLine = true,
            isError = typed.isNotBlank() && amount == null,
            supportingText = { if (typed.isNotBlank() && amount == null) Text("Enter an amount above 0") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        WhenRow(at, now, onChange = { at = it })
    }
    if (asking && question != null) {
        ConfirmDose(question, onDismiss = { asking = false }) {
            asking = false
            save()
        }
    }
}

/** Asks an unusual dose's [question]: a dose that was really given can still be saved. */
@Composable
internal fun ConfirmDose(
    question: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(question, fontSize = 16.sp) },
        confirmButton = { TextButton(onClick = onSave) { Text("Yes, save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Change it") } },
    )
}

/** Logs a temperature in °C with a stepper by tenths. With [initial] it edits that reading. */
@Composable
internal fun TemperatureScreen(
    initial: Entry.Temperature?,
    now: LocalDateTime,
    onBack: () -> Unit,
    onSave: (Entry.Temperature) -> Unit,
) {
    var tenths by rememberSaveable { mutableIntStateOf(initial?.tenths ?: START_TENTHS) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    FormScreen(
        if (initial == null) "Temperature" else "Edit temperature",
        onBack,
        bottom = {
            SaveButton {
                val reading = initial ?: Entry.Temperature(at, YOU, tenths)
                onSave(reading.copy(at = at, tenths = tenths))
            }
        },
    ) {
        SectionLabel("Temperature")
        Stepper("${temperatureText(tenths)} °C") { up -> tenths = stepTemperature(tenths, up) }
        WhenRow(at, now, onChange = { at = it })
    }
}

/**
 * Logs a vaccine by name (names used in the [shown] log offered first) and when it was given, not before
 * the birth. With [initial] it edits that vaccine.
 */
@Composable
internal fun VaccineScreen(
    initial: Entry.Vaccine?,
    shown: Shown,
    onBack: () -> Unit,
    onSave: (Entry.Vaccine) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: shown.now) }
    FormScreen(
        if (initial == null) "Vaccine" else "Edit vaccine",
        onBack,
        bottom = {
            SaveButton(enabled = name.isNotBlank() && beforeBirth(at, shown.born) == null) {
                val vaccine = initial ?: Entry.Vaccine(at, YOU, name)
                onSave(vaccine.copy(at = at, name = name.trim()))
            }
        },
    ) {
        SectionLabel("Vaccine")
        NameField("Which vaccine", name, shown.book.vaccineNames()) { name = it }
        WhenRow(at, shown.now, onChange = { at = it }, born = shown.born)
    }
}
