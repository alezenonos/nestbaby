package com.alezenonos.nestbaby.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.account.AccountScreen
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 1_000L

/** The signed-out screens, driven by [flow]. [now] gives the time for the "send a new code" wait. */
@Composable
internal fun AccountHost(
    flow: AccountFlow,
    now: () -> Long,
) {
    val state by flow.state.collectAsState()
    val status = FormStatus(state.message, state.busy)
    val toWelcome = { flow.show(AccountScreen.Welcome) }
    val toSignIn = { flow.show(AccountScreen.SignIn) }

    when (val screen = state.screen) {
        AccountScreen.Welcome -> WelcomeScreen(onCreate = { flow.show(AccountScreen.Create) }, onSignIn = toSignIn)
        AccountScreen.Create -> {
            BackHandler(onBack = toWelcome)
            CreateAccountScreen(status, onBack = toWelcome, onSignIn = toSignIn) { name, email, password, agreed ->
                flow.createAccount(name, email, password, agreed)
            }
        }
        AccountScreen.SignIn -> {
            BackHandler(onBack = toWelcome)
            SignInScreen(status, onBack = toWelcome, onForgot = { flow.show(AccountScreen.Forgot) }) { email, pass ->
                flow.signIn(email, pass)
            }
        }
        AccountScreen.Forgot -> {
            BackHandler(onBack = toSignIn)
            ForgotPasswordScreen(status, onBack = toSignIn) { email -> flow.requestReset(email) }
        }
        is AccountScreen.Code -> {
            val toCreate = { flow.show(AccountScreen.Create) }
            BackHandler(onBack = toCreate)
            var time by remember { mutableLongStateOf(now()) }
            LaunchedEffect(screen) {
                while (true) {
                    time = now()
                    delay(TICK_MILLIS)
                }
            }
            val actions =
                CodeActions(
                    onChangeEmail = toCreate,
                    onUsedLink = toSignIn,
                    onResend = { flow.resendCode() },
                    onSubmit = { code -> flow.confirmEmail(code) },
                )
            CodeScreen(screen.email, state.secondsUntilResend(time), status, actions)
        }
        is AccountScreen.Reset -> {
            BackHandler(onBack = toSignIn)
            ResetPasswordScreen(screen.email, status, onBack = toSignIn) { code, password ->
                flow.resetPassword(code, password)
            }
        }
    }
}
