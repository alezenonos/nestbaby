package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import com.alezenonos.nestbaby.logbook.beforeBirth
import com.alezenonos.nestbaby.logbook.dayText
import com.alezenonos.nestbaby.logbook.onDay
import com.alezenonos.nestbaby.logbook.pickedTime
import com.alezenonos.nestbaby.logbook.timeText
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

private enum class Picking { DATE, TIME }

/**
 * When the entry happened, as two buttons: the day, and the time. Picking a day goes on to its time. Days
 * after today cannot be picked, nor days before the baby was [born] when that is given. Until a day is picked,
 * a time more than an hour after [now] is taken as the day before, so last night needs no day (see pickedTime).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WhenRow(
    at: LocalDateTime,
    now: LocalDateTime,
    onChange: (LocalDateTime) -> Unit,
    born: LocalDate? = null,
) {
    val today = now.toLocalDate()
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }
    // The day the form opened on: a time taken as last night can be corrected back to it.
    val opened by rememberSaveable { mutableStateOf(at.toLocalDate()) }
    var picked by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel("When")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { picking = Picking.DATE }) {
                Text(dayText(at.toLocalDate(), today), fontSize = 16.sp)
            }
            OutlinedButton(onClick = { picking = Picking.TIME }) { Text(timeText(at), fontSize = 16.sp) }
        }
        born?.let { beforeBirth(at, it) }?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }
    }
    when (picking) {
        Picking.DATE ->
            DateDialog(at.toLocalDate(), (born ?: LocalDate.MIN)..today, onDismiss = { picking = null }) { date ->
                picked = date
                onChange(onDay(date, at, now))
                picking = Picking.TIME
            }
        Picking.TIME ->
            TimeDialog(at, onDismiss = { picking = null }) { hour, minute ->
                onChange(pickedTime(picked, opened, hour, minute, now))
                picking = null
            }
        null -> Unit
    }
}

/**
 * A date picker starting on [date] where only [days] can be picked; [confirm] names its button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateDialog(
    date: LocalDate,
    days: ClosedRange<LocalDate>,
    confirm: String = "Next",
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    // The date picker works in UTC milliseconds at midnight.
    fun dayOf(utcMillis: Long) = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = dayOf(utcTimeMillis) in days
                },
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            // No date while what was typed in the dialog is not a day that can be picked.
            TextButton(enabled = state.selectedDateMillis != null, onClick = {
                state.selectedDateMillis?.let { onPick(dayOf(it)) }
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
