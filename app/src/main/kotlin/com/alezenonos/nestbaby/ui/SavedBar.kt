package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alezenonos.nestbaby.logbook.PhoneSaves
import kotlinx.coroutines.flow.Flow

/** A message about an entry one tap saved, with "Undo" and a way to change it. */
private class Saved(
    override val message: String,
    val onChange: () -> Unit,
) : SnackbarVisuals {
    override val actionLabel = "Undo"
    override val withDismissAction = false
    override val duration = SnackbarDuration.Long
}

/**
 * Says that an entry was saved ([message]), in place of the same news about the one before. Returns whether
 * the parent tapped Undo; tapping "Change time or details" calls [onChange].
 */
internal suspend fun SnackbarHostState.showSaved(
    message: String,
    onChange: () -> Unit,
): Boolean {
    dismissSaved()
    return showSnackbar(Saved(message, onChange)) == SnackbarResult.ActionPerformed
}

private fun SnackbarHostState.dismissSaved() {
    currentSnackbarData?.takeIf { it.visuals is Saved }?.dismiss()
}

/** Keeps the app's short messages, among them each of [refusals], and says what [saves] could not save. */
@Composable
internal fun messagesOf(
    refusals: Flow<String>,
    saves: PhoneSaves?,
): SnackbarHostState {
    val state = remember { SnackbarHostState() }
    LaunchedEffect(refusals) { refusals.collect { state.showSnackbar(it) } }
    if (saves != null) NotSavedHost(saves, state)
    return state
}

/** Where the app's short messages show: refused changes, and what one tap saved. */
@Composable
internal fun Messages(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(state, modifier) { data ->
        val saved = data.visuals as? Saved
        if (saved == null) {
            Snackbar(data)
        } else {
            SavedBar(saved.message, data::performAction) {
                data.dismiss()
                saved.onChange()
            }
        }
    }
}

/**
 * [Messages] over a form or an entry. The news of a one-tap save goes: it would cover the Save button, and
 * its buttons are about another entry.
 */
@Composable
internal fun MessagesOverForms(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(state) { state.dismissSaved() }
    Messages(state, modifier)
}

/** The bar itself: what was saved ([message]), "Undo" and "Change time or details". */
@Composable
internal fun SavedBar(
    message: String,
    onUndo: () -> Unit,
    onChange: () -> Unit,
) {
    Snackbar(
        action = {
            Row {
                BarButton("Undo", onUndo)
                BarButton("Change time or details", onChange)
            }
        },
        actionOnNewLine = true,
        modifier = Modifier.padding(12.dp),
    ) { Text(message) }
}

@Composable
private fun BarButton(
    label: String,
    onClick: () -> Unit,
) = TextButton(onClick = onClick) { Text(label, color = MaterialTheme.colorScheme.inversePrimary) }
