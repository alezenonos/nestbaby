package com.alezenonos.nestbaby.account

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val RESEND_WAIT_MILLIS = 60_000L
private const val MILLIS_PER_SECOND = 1_000L

private const val NEED_NAME = "Enter your name."
private const val NEED_EMAIL = "Enter a valid email address."
private const val NEED_PASSWORD = "Use at least 8 characters for the password."
private const val NEED_AGREEMENT = "Tick the box to create an account."
private const val NEED_TICK = "Tick the box to go on."
private const val NEED_CODE = "Enter the 6-digit code."
private const val WRONG_PAIR = "That email and password don't match an account."
private const val OTHER_ACCOUNT = "That is a different Google account. Choose the one you use for NestBaby."
private const val RESET_SENT = "If that address has an account, we have sent a code."
private const val FAMILY_CHANGED =
    "Someone joined or left your family just now, so nothing was deleted. Close this and try again."
private const val CODE_SENT = "We sent a new code."

/** One of the screens a signed-out parent moves between. */
sealed interface AccountScreen {
    data object Welcome : AccountScreen

    data object Create : AccountScreen

    data object SignIn : AccountScreen

    data object Forgot : AccountScreen

    /** Type the code emailed to [email]; the last one was sent at [sentAt] (epoch milliseconds). */
    data class Code(
        val email: String,
        val sentAt: Long,
    ) : AccountScreen

    /** Type the reset code emailed to [email] and a new password. */
    data class Reset(
        val email: String,
    ) : AccountScreen
}

/** The screen showing, the line under its fields, and whether the service is being asked. */
data class AccountState(
    val screen: AccountScreen,
    val message: String? = null,
    val busy: Boolean = false,
) {
    /** Seconds until "Send a new code" is offered again; 0 when it can be sent or is not on screen. */
    fun secondsUntilResend(now: Long): Int {
        val code = screen as? AccountScreen.Code ?: return 0
        val left = code.sentAt + RESEND_WAIT_MILLIS - now
        return ((left + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).coerceAtLeast(0).toInt()
    }
}

/** What the parent reads after [result]; null when there is nothing to say. */
fun messageFor(result: AccountResult): String? =
    when (result) {
        AccountResult.DONE, AccountResult.NEEDS_CONFIRMATION -> null
        AccountResult.EMAIL_TAKEN -> "That email already has an account. Sign in instead."
        AccountResult.WRONG_PAIR -> WRONG_PAIR
        AccountResult.BAD_CODE -> "That code didn't work. Check it or send a new one."
        AccountResult.PASSWORD_NOT_SAVED -> "Your password was not changed. Ask for a new code and try again."
        AccountResult.TOO_MANY -> "Too many tries. Wait a few minutes and try again."
        AccountResult.FAMILY_CHANGED -> FAMILY_CHANGED
        AccountResult.OTHER_ACCOUNT -> OTHER_ACCOUNT
        AccountResult.OFFLINE -> "You need a connection for this. Check it and try again."
        AccountResult.FAILED -> "Something went wrong. Please try again."
    }

/**
 * The signed-out screens' logic: checks what was typed, asks [service], and says which screen and
 * message follow (accounts and family design, "What a parent sees"). Once the parent is signed in
 * the app's first screen takes over, so success leaves the state as it is.
 *
 * @param scope where the service is asked; it outlives a screen rotation, so a request is not lost.
 * @param now the current time in epoch milliseconds.
 */
class AccountFlow(
    private val service: AccountService,
    private val scope: CoroutineScope,
    private val now: () -> Long,
) {
    private val states = MutableStateFlow(AccountState(AccountScreen.Welcome))
    val state: StateFlow<AccountState> = states

    /** Moves to [screen], as when the parent taps a link or goes back. */
    fun show(screen: AccountScreen) {
        states.value = AccountState(screen)
    }

    /** Creates an account; [agreed] is whether the parent ticked the box about health information. */
    fun createAccount(
        name: String,
        email: String,
        password: String,
        agreed: Boolean,
    ) {
        val cleanName = cleanName(name)
        val cleanEmail = cleanEmail(email)
        when {
            cleanName == null -> say(NEED_NAME)
            cleanEmail == null -> say(NEED_EMAIL)
            !validPassword(password) -> say(NEED_PASSWORD)
            !agreed -> say(NEED_AGREEMENT)
            else ->
                ask({ signUp(cleanName, cleanEmail, password, POLICY_VERSION) }) { result ->
                    if (result == AccountResult.NEEDS_CONFIRMATION) {
                        show(AccountScreen.Code(cleanEmail, now()))
                    } else {
                        say(messageFor(result))
                    }
                }
        }
    }

    fun confirmEmail(code: String) {
        val screen = states.value.screen as? AccountScreen.Code ?: return
        val cleanCode = cleanCode(code) ?: return say(NEED_CODE)
        ask({ confirmEmail(screen.email, cleanCode) }) { say(messageFor(it)) }
    }

    /** Emails a new code, unless the last one went out less than a minute ago. */
    fun resendCode() {
        val screen = states.value.screen as? AccountScreen.Code ?: return
        if (states.value.secondsUntilResend(now()) > 0) return
        ask({ resendCode(screen.email) }) { result ->
            if (result == AccountResult.DONE) {
                states.value = AccountState(screen.copy(sentAt = now()), CODE_SENT)
            } else {
                say(messageFor(result))
            }
        }
    }

    fun signIn(
        email: String,
        password: String,
    ) {
        // A malformed address reads the same as a wrong pair: the screen never says which was wrong.
        val cleanEmail = cleanEmail(email) ?: return say(WRONG_PAIR)
        ask({ signIn(cleanEmail, password) }) { result ->
            if (result == AccountResult.NEEDS_CONFIRMATION) {
                ask({ resendCode(cleanEmail) }) { sent ->
                    // If no code went out, say why and let the parent ask for one straight away.
                    val sentAt = if (sent == AccountResult.DONE) now() else now() - RESEND_WAIT_MILLIS
                    states.value = AccountState(AccountScreen.Code(cleanEmail, sentAt), messageFor(sent))
                }
            } else {
                say(messageFor(result))
            }
        }
    }

    /** Signs in with the account chosen in Google's sheet, or says why it could not be asked. */
    fun withGoogle(answer: GoogleAnswer) {
        if (answer is GoogleSignIn) {
            ask({ signInWithGoogle(answer) }) { say(messageFor(it)) }
        } else {
            say(messageFor(answer))
        }
    }

    /** Finishes a new Google [account]; [agreed] is whether its owner ticked the box about health information. */
    fun finish(
        account: UnfinishedAccount,
        name: String,
        agreed: Boolean,
    ) {
        val cleanName = cleanName(name)
        when {
            account.asksName && cleanName == null -> say(NEED_NAME)
            !agreed -> say(NEED_TICK)
            else -> {
                ask({ finishAccount(cleanName.takeIf { account.asksName }, POLICY_VERSION) }) { say(messageFor(it)) }
            }
        }
    }

    fun requestReset(email: String) {
        val cleanEmail = cleanEmail(email) ?: return say(NEED_EMAIL)
        ask({ requestReset(cleanEmail) }) { result ->
            if (result == AccountResult.OFFLINE || result == AccountResult.TOO_MANY) {
                say(messageFor(result))
            } else {
                // The same answer whether or not the address has an account.
                states.value = AccountState(AccountScreen.Reset(cleanEmail), RESET_SENT)
            }
        }
    }

    fun resetPassword(
        code: String,
        newPassword: String,
    ) {
        val screen = states.value.screen as? AccountScreen.Reset ?: return
        val cleanCode = cleanCode(code)
        when {
            cleanCode == null -> say(NEED_CODE)
            !validPassword(newPassword) -> say(NEED_PASSWORD)
            else ->
                ask({ resetPassword(screen.email, cleanCode, newPassword) }) { result ->
                    if (result == AccountResult.PASSWORD_NOT_SAVED) {
                        // The code is used up, so go back to where a new one is asked for.
                        states.value = AccountState(AccountScreen.Forgot, messageFor(result))
                    } else {
                        say(messageFor(result))
                    }
                }
        }
    }

    private fun say(message: String?) {
        states.update { it.copy(message = message) }
    }

    /**
     * Asks the service, marking the screen busy meanwhile, then hands the answer to [then]. One
     * request at a time; an answer that arrives after the parent moved to another screen is dropped.
     */
    private fun ask(
        call: suspend AccountService.() -> AccountResult,
        then: (AccountResult) -> Unit,
    ) {
        val asked = states.value
        if (asked.busy) return
        states.value = asked.copy(busy = true)
        scope.launch {
            val result = service.call()
            if (states.value.screen != asked.screen) return@launch
            states.update { it.copy(busy = false) }
            then(result)
        }
    }
}
