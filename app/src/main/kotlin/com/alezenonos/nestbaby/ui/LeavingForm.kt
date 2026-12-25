package com.alezenonos.nestbaby.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp

/**
 * What a form's back arrow does, and the phone's own Back while the form is open: [leave], but only once the
 * parent has said so when something on it [changed].
 */
@Composable
internal fun askBeforeLeaving(
    changed: Boolean,
    leave: () -> Unit,
): () -> Unit {
    var asking by rememberSaveable { mutableStateOf(false) }
    val back = { if (changed) asking = true else leave() }
    BackHandler(onBack = back)
    if (asking) {
        ConfirmDiscard(onDismiss = { asking = false }) {
            asking = false
            leave()
        }
    }
    return back
}

/** Asks before a form that was filled in is closed unsaved. */
@Composable
internal fun ConfirmDiscard(
    onDismiss: () -> Unit,
    onDiscard: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text("Leave without saving? What you filled in will be lost.", fontSize = 16.sp) },
        confirmButton = { TextButton(onClick = onDiscard) { Text("Discard") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep editing") } },
    )
}
