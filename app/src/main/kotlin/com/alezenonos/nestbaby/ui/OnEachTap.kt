package com.alezenonos.nestbaby.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.alezenonos.nestbaby.reminders.ReminderTap
import kotlinx.coroutines.flow.Flow

/** Calls [onTap] for each reminder the parent taps. */
@Composable
internal fun OnEachTap(
    taps: Flow<ReminderTap>,
    onTap: (ReminderTap) -> Unit,
) {
    LaunchedEffect(taps) { taps.collect(onTap) }
}
