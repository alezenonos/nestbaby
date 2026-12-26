package com.alezenonos.nestbaby.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.PhoneSaves
import com.alezenonos.nestbaby.logbook.notSavedText

/**
 * Tells the parent each time this phone could not save a change, over any screen, and takes away the one of
 * [messages] that said it was saved. After "Later" the change is still kept, and tried again with the next one.
 */
@Composable
internal fun NotSavedHost(
    saves: PhoneSaves,
    messages: SnackbarHostState,
) {
    val unsaved by saves.unsaved.collectAsState()
    var answered by remember { mutableIntStateOf(0) }
    if (unsaved.count == 0 || unsaved.told == answered) return
    LaunchedEffect(unsaved.told) { messages.currentSnackbarData?.dismiss() }
    val answer = { answered = unsaved.told }
    NotSavedDialog(unsaved.count, onLater = answer) {
        answer()
        saves.retry()
    }
}

/** Says that [count] changes are not saved. */
@Composable
internal fun NotSavedDialog(
    count: Int,
    onLater: () -> Unit,
    onRetry: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text("Not saved yet") },
        text = { Text(notSavedText(count), fontSize = 16.sp) },
        confirmButton = { TextButton(onClick = onRetry) { Text("Try again") } },
        dismissButton = { TextButton(onClick = onLater) { Text("Later") } },
    )
}

/** Covers the screens while the parent is being signed out; it cannot be closed. */
@Composable
internal fun SigningOut() {
    AlertDialog(onDismissRequest = {}, text = { Text("Signing out…", fontSize = 16.sp) }, confirmButton = {})
}
