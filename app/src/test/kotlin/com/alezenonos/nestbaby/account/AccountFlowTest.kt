package com.alezenonos.nestbaby.account

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountFlowTest {
    /** Records what the screens asked the sign-in service for, and answers with [next]. */
    private class FakeService(
        var next: AccountResult = AccountResult.DONE,
    ) : AccountService {
        val calls = mutableListOf<String>()

        /** Answers for one kind of call, by its name, instead of [next]. */
        val answers = mutableMapOf<String, AccountResult>()

        /** While set, a call waits for it before answering, as a slow connection would. */
        var hold: CompletableDeferred<Unit>? = null

        private suspend fun answer(call: String): AccountResult {
            calls += call
            hold?.await()
            return answers[call.substringBefore(' ')] ?: next
        }

        override suspend fun signUp(
            name: String,
            email: String,
            password: String,
            agreedPolicy: String,
        ) = answer("signUp $name $email $password $agreedPolicy")

        override suspend fun confirmEmail(
            email: String,
            code: String,
        ) = answer("confirmEmail $email $code")

        override suspend fun resendCode(email: String) = answer("resendCode $email")

        override suspend fun signIn(
            email: String,
            password: String,
        ) = answer("signIn $email $password")

        override suspend fun requestReset(email: String) = answer("requestReset $email")

        override suspend fun resetPassword(
            email: String,
            code: String,
            newPassword: String,
        ) = answer("resetPassword $email $code $newPassword")

        override suspend fun signInWithGoogle(google: GoogleSignIn): AccountResult {
            val (token, nonce) = google
            return answer("signInWithGoogle $token $nonce")
        }

        override suspend fun finishAccount(
            name: String?,
            agreedPolicy: String,
        ) = answer("finishAccount $name $agreedPolicy")

        override suspend fun deleteAccount(
            proof: Proof,
            deletesLog: Boolean,
        ) = error("not used")
    }

    private var clock = 1_000_000L
    private val service = FakeService()

    // Runs each request at once, on the calling thread.
    private val scope = CoroutineScope(UnconfinedTestDispatcher())
    private val flow = AccountFlow(service, scope) { clock }

    private val state get() = flow.state.value

    private fun signedUp() {
        service.next = AccountResult.NEEDS_CONFIRMATION
        flow.createAccount("Alex", "alex@example.com", "password1", agreed = true)
        service.calls.clear()
    }

    @Test
    fun `starts on the welcome screen with no message`() {
        assertEquals(AccountState(AccountScreen.Welcome), state)
    }

    @Test
    fun `moving to another screen clears the message`() {
        flow.signIn("alex", "password1")
        flow.show(AccountScreen.Create)
        assertEquals(AccountState(AccountScreen.Create), state)
    }

    @Test
    fun `creating an account sends cleaned details and moves to the code screen`() {
        service.next = AccountResult.NEEDS_CONFIRMATION
        flow.createAccount(" Alex ", " Alex@Example.com ", "password1", agreed = true)
        assertEquals(listOf("signUp Alex alex@example.com password1 2026-12-25"), service.calls)
        assertEquals(AccountState(AccountScreen.Code("alex@example.com", sentAt = clock)), state)
    }

    @Test
    fun `creating an account checks each field before asking the service`() {
        flow.show(AccountScreen.Create)
        flow.createAccount(" ", "alex@example.com", "password1", agreed = true)
        assertEquals("Enter your name.", state.message)
        flow.createAccount("Alex", "alex", "password1", agreed = true)
        assertEquals("Enter a valid email address.", state.message)
        flow.createAccount("Alex", "alex@example.com", "short", agreed = true)
        assertEquals("Use at least 8 characters for the password.", state.message)
        assertEquals(AccountScreen.Create, state.screen)
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `creating an account without ticking the box asks for it and sends nothing`() {
        flow.show(AccountScreen.Create)
        flow.createAccount("Alex", "alex@example.com", "password1", agreed = false)
        assertEquals("Tick the box to create an account.", state.message)
        assertEquals(AccountScreen.Create, state.screen)
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `an email already in use points to signing in`() {
        flow.show(AccountScreen.Create)
        service.next = AccountResult.EMAIL_TAKEN
        flow.createAccount("Alex", "alex@example.com", "password1", agreed = true)
        assertEquals("That email already has an account. Sign in instead.", state.message)
        assertEquals(AccountScreen.Create, state.screen)
    }

    @Test
    fun `creating an account with no connection says a connection is needed`() {
        service.next = AccountResult.OFFLINE
        flow.createAccount("Alex", "alex@example.com", "password1", agreed = true)
        assertEquals("You need a connection for this. Check it and try again.", state.message)
    }

    @Test
    fun `an unexpected failure asks the parent to try again`() {
        service.next = AccountResult.FAILED
        flow.createAccount("Alex", "alex@example.com", "password1", agreed = true)
        assertEquals("Something went wrong. Please try again.", state.message)
    }

    @Test
    fun `too many tries asks the parent to wait`() {
        service.next = AccountResult.TOO_MANY
        flow.createAccount("Alex", "alex@example.com", "password1", agreed = true)
        assertEquals("Too many tries. Wait a few minutes and try again.", state.message)
        flow.show(AccountScreen.Forgot)
        flow.requestReset("alex@example.com")
        assertEquals(AccountState(AccountScreen.Forgot, "Too many tries. Wait a few minutes and try again."), state)
    }

    @Test
    fun `the service's refusal codes map to results`() {
        assertEquals(AccountResult.EMAIL_TAKEN, resultForRefusal("email_exists"))
        assertEquals(AccountResult.EMAIL_TAKEN, resultForRefusal("user_already_exists"))
        assertEquals(AccountResult.NEEDS_CONFIRMATION, resultForRefusal("email_not_confirmed"))
        assertEquals(AccountResult.WRONG_PAIR, resultForRefusal("invalid_credentials"))
        assertEquals(AccountResult.BAD_CODE, resultForRefusal("otp_expired"))
        assertEquals(AccountResult.TOO_MANY, resultForRefusal("over_email_send_rate_limit"))
        assertEquals(AccountResult.TOO_MANY, resultForRefusal("over_request_rate_limit"))
        assertEquals(AccountResult.FAILED, resultForRefusal("weak_password"))
        assertEquals(AccountResult.FAILED, resultForRefusal(null))
    }

    @Test
    fun `a pasted code with spaces is confirmed against the address it was sent to`() {
        signedUp()
        service.next = AccountResult.DONE
        flow.confirmEmail("123 456")
        assertEquals(listOf("confirmEmail alex@example.com 123456"), service.calls)
        assertNull(state.message)
    }

    @Test
    fun `a wrong or expired code gets the one message`() {
        signedUp()
        service.next = AccountResult.BAD_CODE
        flow.confirmEmail("123456")
        assertEquals("That code didn't work. Check it or send a new one.", state.message)
        assertEquals(AccountScreen.Code("alex@example.com", sentAt = clock), state.screen)
    }

    @Test
    fun `a code that is not 6 digits is not sent to the service`() {
        signedUp()
        flow.confirmEmail("12345")
        assertEquals("Enter the 6-digit code.", state.message)
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `confirming does nothing away from the code screen`() {
        flow.confirmEmail("123456")
        assertTrue(service.calls.isEmpty())
        assertEquals(AccountState(AccountScreen.Welcome), state)
    }

    @Test
    fun `a new code can be sent only after a minute`() {
        signedUp()
        val sentAt = clock
        assertEquals(60, state.secondsUntilResend(clock))
        clock += 59_999
        assertEquals(1, state.secondsUntilResend(clock))
        flow.resendCode()
        assertTrue(service.calls.isEmpty())

        clock += 1
        assertEquals(0, state.secondsUntilResend(clock))
        assertEquals(0, state.secondsUntilResend(clock + 5_000))
        service.next = AccountResult.DONE
        flow.resendCode()
        assertEquals(listOf("resendCode alex@example.com"), service.calls)
        assertEquals(AccountScreen.Code("alex@example.com", sentAt = sentAt + 60_000), state.screen)
        assertEquals("We sent a new code.", state.message)
    }

    @Test
    fun `a new code that could not be sent keeps the old wait and says why`() {
        signedUp()
        val sentAt = clock
        clock += 60_000
        service.next = AccountResult.OFFLINE
        flow.resendCode()
        assertEquals(AccountScreen.Code("alex@example.com", sentAt = sentAt), state.screen)
        assertEquals("You need a connection for this. Check it and try again.", state.message)
    }

    @Test
    fun `screens other than the code screen have nothing to resend`() {
        assertEquals(0, state.secondsUntilResend(clock))
    }

    @Test
    fun `signing in sends the cleaned email and the password as typed`() {
        flow.show(AccountScreen.SignIn)
        flow.signIn(" Alex@Example.com ", " pass word ")
        assertEquals(listOf("signIn alex@example.com  pass word "), service.calls)
        assertNull(state.message)
    }

    @Test
    fun `a wrong pair and a malformed email get the same message`() {
        flow.show(AccountScreen.SignIn)
        flow.signIn("not an email", "password1")
        val malformed = state.message
        assertEquals(0, service.calls.size)
        flow.show(AccountScreen.SignIn)
        service.next = AccountResult.WRONG_PAIR
        flow.signIn("alex@example.com", "wrong-password")
        assertEquals("That email and password don't match an account.", malformed)
        assertEquals(malformed, state.message)
    }

    @Test
    fun `signing in before confirming sends a code and shows the code screen`() {
        flow.show(AccountScreen.SignIn)
        service.next = AccountResult.NEEDS_CONFIRMATION
        service.answers["resendCode"] = AccountResult.DONE
        flow.signIn("alex@example.com", "password1")
        assertEquals(listOf("signIn alex@example.com password1", "resendCode alex@example.com"), service.calls)
        assertEquals(AccountState(AccountScreen.Code("alex@example.com", sentAt = clock)), state)
    }

    @Test
    fun `signing in before confirming says so when no code could be sent and lets the parent ask again`() {
        service.next = AccountResult.NEEDS_CONFIRMATION
        service.answers["resendCode"] = AccountResult.TOO_MANY
        flow.signIn("alex@example.com", "password1")
        val shown = state
        assertEquals(AccountScreen.Code("alex@example.com", sentAt = clock - 60_000), shown.screen)
        assertEquals("Too many tries. Wait a few minutes and try again.", shown.message)
        assertEquals(0, shown.secondsUntilResend(clock))
    }

    @Test
    fun `a reset whose password could not be saved goes back to asking for a new code`() {
        flow.requestReset("alex@example.com")
        service.next = AccountResult.PASSWORD_NOT_SAVED
        flow.resetPassword("654321", "new-password")
        assertEquals(
            AccountState(AccountScreen.Forgot, "Your password was not changed. Ask for a new code and try again."),
            state,
        )
    }

    @Test
    fun `asking for a reset answers the same whether or not the address has an account`() {
        val sent = "If that address has an account, we have sent a code."
        for (answer in listOf(AccountResult.DONE, AccountResult.FAILED)) {
            flow.show(AccountScreen.Forgot)
            service.next = answer
            flow.requestReset(" Alex@Example.com ")
            assertEquals(AccountState(AccountScreen.Reset("alex@example.com"), sent), state)
        }
        assertEquals(List(2) { "requestReset alex@example.com" }, service.calls)
    }

    @Test
    fun `asking for a reset needs a connection and a valid address`() {
        flow.show(AccountScreen.Forgot)
        flow.requestReset("alex")
        assertEquals(AccountState(AccountScreen.Forgot, "Enter a valid email address."), state)
        assertTrue(service.calls.isEmpty())
        service.next = AccountResult.OFFLINE
        flow.requestReset("alex@example.com")
        assertEquals(AccountScreen.Forgot, state.screen)
        assertEquals("You need a connection for this. Check it and try again.", state.message)
    }

    @Test
    fun `a reset sends the code and the new password for the address asked about`() {
        flow.requestReset("alex@example.com")
        service.calls.clear()
        flow.resetPassword(" 654 321", "new-password")
        assertEquals(listOf("resetPassword alex@example.com 654321 new-password"), service.calls)
        assertNull(state.message)
    }

    @Test
    fun `a reset checks the code and the new password first`() {
        flow.requestReset("alex@example.com")
        service.calls.clear()
        flow.resetPassword("1", "new-password")
        assertEquals("Enter the 6-digit code.", state.message)
        flow.resetPassword("654321", "short")
        assertEquals("Use at least 8 characters for the password.", state.message)
        assertTrue(service.calls.isEmpty())
        service.next = AccountResult.BAD_CODE
        flow.resetPassword("654321", "new-password")
        assertEquals("That code didn't work. Check it or send a new one.", state.message)
        assertEquals(AccountScreen.Reset("alex@example.com"), state.screen)
    }

    @Test
    fun `resetting does nothing away from the reset screen`() {
        flow.resetPassword("654321", "new-password")
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `the screens are busy only while the service is working`() {
        assertFalse(state.busy)
        var busyDuringCall = false
        val watching =
            object : AccountService by service {
                override suspend fun signIn(
                    email: String,
                    password: String,
                ): AccountResult {
                    busyDuringCall = watched.state.value.busy
                    return AccountResult.WRONG_PAIR
                }

                lateinit var watched: AccountFlow
            }
        val watched = AccountFlow(watching, scope) { clock }
        watching.watched = watched
        watched.signIn("alex@example.com", "password1")
        assertTrue(busyDuringCall)
        assertFalse(watched.state.value.busy)
    }

    @Test
    fun `an answer that arrives after the parent moved to another screen changes nothing`() {
        val hold = CompletableDeferred<Unit>()
        service.hold = hold
        flow.show(AccountScreen.Forgot)
        flow.requestReset("alex@example.com")
        flow.show(AccountScreen.SignIn)
        hold.complete(Unit)
        assertEquals(AccountState(AccountScreen.SignIn), state)
    }

    @Test
    fun `a late sign-up answer does not replace the screen the parent moved to`() {
        val hold = CompletableDeferred<Unit>()
        service.hold = hold
        service.next = AccountResult.NEEDS_CONFIRMATION
        flow.show(AccountScreen.Create)
        flow.createAccount("Alex", "alex@example.com", "password1", agreed = true)
        flow.show(AccountScreen.SignIn)
        hold.complete(Unit)
        assertEquals(AccountState(AccountScreen.SignIn), state)
    }

    @Test
    fun `a second request while one is pending is not sent`() {
        service.hold = CompletableDeferred()
        flow.show(AccountScreen.SignIn)
        flow.signIn("alex@example.com", "password1")
        flow.signIn("alex@example.com", "password1")
        assertEquals(listOf("signIn alex@example.com password1"), service.calls)
        assertTrue(state.busy)
    }

    private val google = GoogleSignIn("token", "nonce")
    private val newAccount = UnfinishedAccount("alex@example.com", "Alex Smith", asksName = true)

    @Test
    fun `an account chosen in Google's sheet signs in`() {
        flow.withGoogle(google)
        assertEquals(listOf("signInWithGoogle token nonce"), service.calls)
        assertEquals(AccountState(AccountScreen.Welcome), state)
    }

    @Test
    fun `a Google sign-in that fails says so on the welcome screen`() {
        service.next = AccountResult.OFFLINE
        flow.withGoogle(google)
        assertEquals("You need a connection for this. Check it and try again.", state.message)
    }

    @Test
    fun `closing Google's sheet asks nothing and clears the last message`() {
        flow.withGoogle(GoogleUnavailable)
        assertEquals("Google sign-in isn't available on this phone.", state.message)
        flow.withGoogle(GoogleClosed)
        assertNull(state.message)
        assertEquals(emptyList<String>(), service.calls)
    }

    @Test
    fun `finishing a Google account keeps the name and the policy agreed to`() {
        flow.finish(newAccount, " Alex ", agreed = true)
        assertEquals(listOf("finishAccount Alex 2026-12-25"), service.calls)
        assertEquals(AccountState(AccountScreen.Welcome), state)
    }

    @Test
    fun `finishing checks the name and the box before asking the service`() {
        flow.finish(newAccount, " ", agreed = true)
        assertEquals("Enter your name.", state.message)
        flow.finish(newAccount, "Alex", agreed = false)
        assertEquals("Tick the box to go on.", state.message)
        assertEquals(emptyList<String>(), service.calls)
    }

    @Test
    fun `an account that already has a name only agrees`() {
        flow.finish(newAccount.copy(asksName = false), "Someone else", agreed = false)
        assertEquals("Tick the box to go on.", state.message)
        flow.finish(newAccount.copy(asksName = false), "Someone else", agreed = true)
        assertEquals(listOf("finishAccount null 2026-12-25"), service.calls)
    }

    @Test
    fun `finishing without a connection says one is needed`() {
        service.next = AccountResult.OFFLINE
        flow.finish(newAccount, "Alex", agreed = true)
        assertEquals("You need a connection for this. Check it and try again.", state.message)
    }
}
