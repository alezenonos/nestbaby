package com.alezenonos.nestbaby.ui.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.account.GoogleAnswer
import com.alezenonos.nestbaby.account.UnfinishedAccount
import com.alezenonos.nestbaby.sync.backend.GoogleSheet
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.theme.LocalPalette

/** Google's own colours for its button (its branding guidelines), not the app's. */
private class GoogleLook(
    val fill: Color,
    val ink: Color,
    val line: Color,
)

private val lightGoogle = GoogleLook(Color.White, Color(0xFF1F1F1F), Color(0xFF747775))
private val darkGoogle = GoogleLook(Color(0xFF131314), Color(0xFFE3E3E3), Color(0xFF8E918F))

/** Opens [sheet] and hands its answer to [onAnswer]; null without a sheet. */
@Composable
internal fun askingGoogle(
    sheet: GoogleSheet?,
    onAnswer: (GoogleAnswer) -> Unit,
): (() -> Unit)? {
    val activity = LocalContext.current
    return sheet?.let { { it.ask(activity, onAnswer) } }
}

@Composable
internal fun GoogleButton(
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val look = if (LocalPalette.current.dark) darkGoogle else lightGoogle
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = look.fill, contentColor = look.ink),
        border = BorderStroke(1.dp, look.line),
    ) {
        Image(painterResource(R.drawable.ic_google), contentDescription = null, Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text("Continue with Google", fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * What a new Google [account] still needs: a name, unless it has one, and the agreement about health
 * information. Whoever does not agree can sign out ([onOther]) or delete the account ([onDelete]).
 */
@Composable
internal fun FinishAccountScreen(
    account: UnfinishedAccount,
    status: FormStatus,
    onOther: () -> Unit,
    onDelete: () -> Unit,
    onSubmit: (name: String, agreed: Boolean) -> Unit,
) {
    var name by rememberSaveable(account.email) { mutableStateOf(account.name) }
    var agreed by rememberSaveable(account.email) { mutableStateOf(false) }
    FormScreen(
        title = "One last thing",
        onBack = onOther,
        bottom = {
            SaveButton("Continue", enabled = !status.busy) { onSubmit(name, agreed) }
            TextButton(onClick = onOther, enabled = !status.busy, modifier = Modifier.fillMaxWidth()) {
                Text("Use another account")
            }
            DeleteAccountButton(onDelete)
        },
    ) {
        Text("Signed in as ${account.email}", fontSize = 16.sp)
        if (account.asksName) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Your name") },
                supportingText = { Text("The other parent sees this next to what you log") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        HealthConsent(agreed) { agreed = it }
        PolicyLinks()
        Message(status.message)
    }
}
