package com.alezenonos.nestbaby.ui.account

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.theme.Muted

/** The first screen for a signed-out parent. */
@Composable
internal fun WelcomeScreen(
    onCreate: () -> Unit,
    onSignIn: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, Modifier.size(140.dp))
        Text("NestBaby", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Feeds, nappies and health for your baby, shared between both parents.",
            fontSize = 16.sp,
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        SaveButton("Create an account", onClick = onCreate)
        SecondaryButton("I have an account", onClick = onSignIn)
    }
}

@Composable
internal fun CreateAccountScreen(
    status: FormStatus,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSubmit: (name: String, email: String, password: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    FormScreen(
        title = "Create an account",
        onBack = onBack,
        bottom = {
            SaveButton("Create account", enabled = !status.busy) { onSubmit(name, email, password) }
            TextButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) { Text("I already have an account") }
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Your name") },
            supportingText = { Text("The other parent sees this next to what you log") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
        EmailField(email) { email = it }
        PasswordField("Password", password) { password = it }
        Text("You need a connection to create an account. We will email you a 6-digit code.", color = Muted)
        Message(status.message)
    }
}

/** Type the code emailed to [email]. [resendIn] is the seconds until a new code can be sent. */
@Composable
internal fun CodeScreen(
    email: String,
    resendIn: Int,
    status: FormStatus,
    actions: CodeActions,
) {
    var code by rememberSaveable { mutableStateOf("") }
    FormScreen(
        title = "Check your email",
        onBack = actions.onChangeEmail,
        bottom = {
            SaveButton("Confirm", enabled = !status.busy) { actions.onSubmit(code) }
            SecondaryButton(
                label = if (resendIn > 0) "Send a new code in $resendIn s" else "Send a new code",
                enabled = resendIn == 0 && !status.busy,
                onClick = actions.onResend,
            )
            TextButton(onClick = actions.onChangeEmail, modifier = Modifier.fillMaxWidth()) { Text("Change email") }
        },
    ) {
        Text("We sent a 6-digit code to $email. Type it here to finish creating your account.", fontSize = 16.sp)
        CodeField(code) { code = it }
        Message(status.message)
        // The email can carry a link instead of a code, depending on how the sender is set up.
        Text("If the email has a link instead of a code, open the link, then sign in here.", color = Muted)
        TextButton(onClick = actions.onUsedLink) { Text("I used the link, sign in") }
    }
}

@Composable
internal fun SignInScreen(
    status: FormStatus,
    onBack: () -> Unit,
    onForgot: () -> Unit,
    onSubmit: (email: String, password: String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    FormScreen(
        title = "Sign in",
        onBack = onBack,
        bottom = {
            SaveButton("Sign in", enabled = !status.busy) { onSubmit(email, password) }
            TextButton(onClick = onForgot, modifier = Modifier.fillMaxWidth()) { Text("Forgot password") }
        },
    ) {
        EmailField(email) { email = it }
        PasswordField("Password", password, hint = null) { password = it }
        Message(status.message)
    }
}

@Composable
internal fun ForgotPasswordScreen(
    status: FormStatus,
    onBack: () -> Unit,
    onSubmit: (email: String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    FormScreen(
        title = "Forgot password",
        onBack = onBack,
        bottom = { SaveButton("Email me a code", enabled = !status.busy) { onSubmit(email) } },
    ) {
        Text("Enter your email and we will send a 6-digit code to set a new password.", fontSize = 16.sp)
        EmailField(email) { email = it }
        Message(status.message)
    }
}

/** Type the reset code sent to [email] and a new password. */
@Composable
internal fun ResetPasswordScreen(
    email: String,
    status: FormStatus,
    onBack: () -> Unit,
    onSubmit: (code: String, newPassword: String) -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    FormScreen(
        title = "Set a new password",
        onBack = onBack,
        bottom = { SaveButton("Save password", enabled = !status.busy) { onSubmit(code, password) } },
    ) {
        Text("Type the code sent to $email and choose a new password.", fontSize = 16.sp)
        CodeField(code) { code = it }
        PasswordField("New password", password) { password = it }
        Message(status.message)
    }
}

/** Signed in without a family. The two ways forward arrive with the family screens. */
@Composable
internal fun ChoiceScreen(onSignOut: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Text("You're in", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text("Start your baby's log, or join the one the other parent started.", fontSize = 16.sp, color = Muted)
        Spacer(Modifier.height(8.dp))
        SaveButton("Create your baby's profile", enabled = false) {}
        SecondaryButton("I have an invite code", enabled = false) {}
        Text("These two steps are being built and arrive in the next update.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
    }
}

/** Shown while the saved session or the first sync is loading. */
@Composable
internal fun LoadingScreen(onSignOut: (() -> Unit)?) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text("Getting things ready…", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text("This needs a connection the first time.", color = Muted)
        Spacer(Modifier.weight(1f))
        onSignOut?.let { TextButton(onClick = it) { Text("Sign out") } }
    }
}
