package com.alezenonos.nestbaby.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.family.DeletionQuestion
import com.alezenonos.nestbaby.family.DeletionState
import com.alezenonos.nestbaby.ui.theme.HealthTint

/** Opens the question before deleting the account; under "Sign out" wherever that is offered. */
@Composable
internal fun DeleteAccountButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, colors = red(), modifier = Modifier.fillMaxWidth()) { Text("Delete my account") }
}

/**
 * Says what deleting the account does ([question]) and asks for the password, or for their Google
 * account again where there is none; [state] has what followed.
 */
@Composable
internal fun DeleteAccountDialog(
    question: DeletionQuestion,
    state: DeletionState,
    onDelete: (password: String) -> Unit,
    onGoogle: () -> Unit,
    onCancel: () -> Unit,
) {
    // Not saved across a rotation: a password does not belong in the saved screen state.
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(question.title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(question.text, fontSize = 16.sp)
                if (state.byGoogle) {
                    Text("To delete it, choose your Google account once more.", fontSize = 16.sp)
                } else {
                    PasswordField("Your password", password, hint = null) { password = it }
                }
                Message(state.message)
            }
        },
        confirmButton = {
            val delete = if (state.byGoogle) onGoogle else ({ onDelete(password) })
            TextButton(onClick = delete, enabled = !state.busy, colors = red()) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = !state.busy) { Text("Cancel") } },
    )
}

@Composable
private fun red() = ButtonDefaults.textButtonColors(contentColor = HealthTint.foreground)
