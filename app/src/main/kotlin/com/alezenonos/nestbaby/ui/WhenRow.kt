package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CalendarLocale
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerFormatter
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLocale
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
import java.util.Locale

private enum class Picking { DATE, TIME }

// English as written in Sweden: a date is typed year first there, as dateText writes it, and weeks start on Monday.
private val YEAR_FIRST_ENGLISH: Locale =
    Locale
        .Builder()
        .setLanguage("en")
        .setRegion("SE")
        .build()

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
 * A date picker starting on [date] where only [days] can be picked; [confirm] names its button. In English a
 * date is typed year first, as the rest of the app writes it, also on a phone set to the United States.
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
    val selectable =
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = dayOf(utcTimeMillis) in days
        }
    val phone = LocalLocale.current.platformLocale
    val locale = if (phone.language == Locale.ENGLISH.language) YEAR_FIRST_ENGLISH else phone
    val state =
        rememberSaveable(saver = pickerSaver(locale, selectable)) {
            val start = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            DatePickerState(locale, start, selectableDates = selectable)
        }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            // No date while what was typed in the dialog is not a day that can be picked.
            TextButton(enabled = state.selectedDateMillis != null, onClick = {
                state.selectedDateMillis?.let { onPick(dayOf(it)) }
            }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state = state, dateFormatter = remember(locale) { InLocale(locale) }) }
}

/** Keeps what was picked, the month on show and whether it is being typed when the phone is turned. */
@OptIn(ExperimentalMaterial3Api::class)
private fun pickerSaver(
    locale: Locale,
    selectable: SelectableDates,
) = listSaver<DatePickerState, Any?>(
    save = { listOf(it.selectedDateMillis, it.displayedMonthMillis, it.displayMode == DisplayMode.Input) },
    restore = { (picked, month, typing) ->
        val mode = if (typing == true) DisplayMode.Input else DisplayMode.Picker
        DatePickerState(
            locale,
            initialSelectedDateMillis = picked as Long?,
            initialDisplayedMonthMillis = month as Long?,
            initialDisplayMode = mode,
            selectableDates = selectable,
        )
    },
)

/** The picker's own way of writing dates, in [chosen]: its headline goes by the phone's region otherwise. */
@OptIn(ExperimentalMaterial3Api::class)
private class InLocale(
    private val chosen: Locale,
    private val usual: DatePickerFormatter = DatePickerDefaults.dateFormatter(),
) : DatePickerFormatter by usual {
    override fun formatDate(
        dateMillis: Long?,
        locale: CalendarLocale,
        forContentDescription: Boolean,
    ) = usual.formatDate(dateMillis, chosen, forContentDescription)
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
