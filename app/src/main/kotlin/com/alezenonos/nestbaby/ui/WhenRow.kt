package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.timeOnDay
import com.alezenonos.nestbaby.logbook.whenText
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

private enum class Picking { DATE, TIME }

/**
 * When the entry happened, as a button that opens a time picker ([pickDate]: a date picker first).
 * Dates after today cannot be picked; without the date picker, a time more than an hour after [now]
 * is taken as the day before.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WhenRow(
    at: LocalDateTime,
    now: LocalDateTime,
    onChange: (LocalDateTime) -> Unit,
    pickDate: Boolean = false,
) {
    val today = now.toLocalDate()
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }
    // The day the form opened on: a time taken as last night can be corrected back to it.
    val formDay = rememberSaveable { at.toLocalDate() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel("When")
        OutlinedButton(onClick = { picking = if (pickDate) Picking.DATE else Picking.TIME }) {
            Text(whenText(at, today), fontSize = 16.sp)
        }
    }
    when (picking) {
        Picking.DATE ->
            DateDialog(at.toLocalDate(), today, onDismiss = { picking = null }) { date ->
                onChange(date.atTime(at.toLocalTime()))
                picking = Picking.TIME
            }
        Picking.TIME ->
            TimeDialog(at, onDismiss = { picking = null }) { hour, minute ->
                // Without a date picker, a time well after now means last night (see timeOnDay).
                if (pickDate) {
                    onChange(at.toLocalDate().atTime(hour, minute))
                } else {
                    onChange(timeOnDay(formDay, hour, minute, now))
                }
                picking = null
            }
        null -> Unit
    }
}

/** A date picker starting on [date] where dates after [today] cannot be picked; [confirm] names its button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateDialog(
    date: LocalDate,
    today: LocalDate,
    confirm: String = "Next",
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    // The date picker works in UTC milliseconds at midnight.
    fun LocalDate.millis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = date.millis(),
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.millis()
                },
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            // No date while what was typed in the dialog is not a day that can be picked.
            TextButton(enabled = state.selectedDateMillis != null, onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state = state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    at: LocalDateTime,
    onDismiss: () -> Unit,
    onPick: (hour: Int, minute: Int) -> Unit,
) {
    val state = rememberTimePickerState(initialHour = at.hour, initialMinute = at.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onPick(state.hour, state.minute) }) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = { TimePicker(state = state) },
    )
}
