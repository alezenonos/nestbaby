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
import com.alezenonos.nestbaby.account.UnfinishedAccount
import com.alezenonos.nestbaby.sync.backend.GoogleSheet
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 1_000L

/** The new Google [account] that still has to agree, null when there is none, and its two other ways on. */
internal class Finishing(
    val account: UnfinishedAccount?,
    val onSignOut: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * The signed-out screens, driven by [flow]. [now] gives the time for the "send a new code" wait, and [google]
 * asks for a Google account, null in a build that cannot. [finishing] comes first when it has an account.
 */
@Composable
internal fun AccountHost(
    flow: AccountFlow,
    now: () -> Long,
    google: GoogleSheet?,
    finishing: Finishing,
) {
    val state by flow.state.collectAsState()
    val status = FormStatus(state.message, state.busy)
    if (finishing.account != null) return FinishHost(flow, status, finishing.account, finishing)
    val toWelcome = { flow.show(AccountScreen.Welcome) }
    val toSignIn = { flow.show(AccountScreen.SignIn) }

    when (val screen = state.screen) {
        AccountScreen.Welcome -> {
            val toCreate = { flow.show(AccountScreen.Create) }
            WelcomeScreen(toCreate, toSignIn, status, askingGoogle(google, flow::withGoogle))
        }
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

@Composable
private fun FinishHost(
    flow: AccountFlow,
    status: FormStatus,
    account: UnfinishedAccount,
    finishing: Finishing,
) {
    // Not while the answer is being saved. The message goes too: it is about this screen, not the first one.
    val leave = {
        if (!status.busy) {
            flow.show(AccountScreen.Welcome)
            finishing.onSignOut()
        }
    }
    BackHandler(onBack = leave)
    FinishAccountScreen(account, status, onOther = leave, onDelete = finishing.onDelete) { name, agreed ->
        flow.finish(account, name, agreed)
    }
}
