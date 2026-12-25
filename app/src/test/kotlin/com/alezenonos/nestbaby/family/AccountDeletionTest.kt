package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.account.AccountResult
import com.alezenonos.nestbaby.account.GoogleClosed
import com.alezenonos.nestbaby.account.GoogleSignIn
import com.alezenonos.nestbaby.account.GoogleUnavailable
import com.alezenonos.nestbaby.account.PasswordProof
import com.alezenonos.nestbaby.account.Proof
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

// Expected values come from the delete account design (docs/superpowers/specs/2026-12-22-delete-account-design.md):
// the log stays while a parent remains, the dialog says which, and the server is told what it said.
@OptIn(ExperimentalCoroutinesApi::class)
class AccountDeletionTest {
    private val alex = FamilyMember("alex", "Alex", "owner", null)
    private val sam = FamilyMember("sam", "Sam", "parent", null)
    private val maria = FamilyMember("maria", "Maria", "guest", null, "grandmother")

    private fun view(
        userId: String,
        vararg members: FamilyMember,
    ) = FamilyView(
        userId = userId,
        familyId = "family",
        childId = "child",
        childName = "Mia",
        birthDate = LocalDate.of(2026, 10, 1),
        isOwner = userId == "alex",
        members = members.toList(),
    )

    private val asked = mutableListOf<Pair<Proof, Boolean>>()
    private var next = AccountResult.DONE
    private var hold: CompletableDeferred<Unit>? = null
    private var waiting = 0
    private var googleOnly = false
    private val deletion =
        AccountDeletion({ waiting }, CoroutineScope(UnconfinedTestDispatcher()), { googleOnly }) { proof, deletesLog ->
            asked += proof to deletesLog
            hold?.await()
            next
        }
    private val state get() = deletion.state.value

    @Test
    fun `an owner with another parent is told who takes over`() {
        val question = deletionQuestion(view("alex", alex, sam, maria))
        assertEquals("Delete your account?", question.title)
        assertEquals(
            "Your account and name go for good. Sam becomes the owner and keeps Mia's log. What you logged " +
                "stays in it, shown as \"Someone\". This cannot be undone.",
            question.text,
        )
        assertEquals(false, question.deletesLog)
    }

    @Test
    fun `the other parent is told that what they logged stays`() {
        val question = deletionQuestion(view("sam", alex, sam))
        assertEquals("Delete your account?", question.title)
        assertEquals(
            "Your account and name go for good. What you logged stays in Mia's log, shown as \"Someone\". " +
                "This cannot be undone.",
            question.text,
        )
        assertEquals(false, question.deletesLog)
    }

    // A guest's phone holds no member but themselves, so "no other parent here" must not read as "only parent".
    @Test
    fun `a guest is told that what they logged stays`() {
        val question = deletionQuestion(view("maria", maria))
        assertEquals("Delete your account?", question.title)
        assertEquals(false, question.deletesLog)
    }

    @Test
    fun `an only parent is told that the log goes`() {
        val question = deletionQuestion(view("alex", alex))
        assertEquals("Delete your account and Mia's log?", question.title)
        assertEquals(
            "You are the only parent, so Mia's profile, everything logged and every memory go for good, with " +
                "your account. To keep the log, save a copy first. This cannot be undone.",
            question.text,
        )
        assertEquals(true, question.deletesLog)
    }

    @Test
    fun `an only parent with a guest is told that the guest loses the log too`() {
        val question = deletionQuestion(view("alex", alex, maria))
        assertEquals(
            "You are the only parent, so Mia's profile, everything logged and every memory go for good, with " +
                "your account. Your guests lose the log too. To keep the log, save a copy first. " +
                "This cannot be undone.",
            question.text,
        )
        assertEquals(true, question.deletesLog)
    }

    @Test
    fun `someone without a family is asked about their account only`() {
        val question = deletionQuestion(null)
        assertEquals("Delete your account?", question.title)
        assertEquals(
            "Your account and name go for good. Anything you logged in a family you left stays there without " +
                "your name. This cannot be undone.",
            question.text,
        )
        assertEquals(false, question.deletesLog)
    }

    @Test
    fun `nothing is asked until the button is tapped, and Cancel closes it`() {
        assertEquals(DeletionState(), state)
        deletion.ask(null)
        assertEquals(DeletionState(deletionQuestion(null)), state)
        deletion.cancel()
        assertEquals(DeletionState(), state)
    }

    @Test
    fun `deleting sends the password and that the log stays`() {
        deletion.ask(view("alex", alex, sam))
        deletion.delete("secret pass")
        assertEquals(listOf(PasswordProof("secret pass") to false), asked)
    }

    @Test
    fun `deleting sends that the log goes when the parent was told so`() {
        deletion.ask(view("alex", alex))
        deletion.delete("secret pass")
        assertEquals(listOf(PasswordProof("secret pass") to true), asked)
    }

    @Test
    fun `nothing is sent without a password`() {
        val question = deletionQuestion(view("alex", alex))
        deletion.ask(view("alex", alex))
        deletion.delete("")
        assertEquals(emptyList<Any>(), asked)
        assertEquals(DeletionState(question, "Enter your password."), state)
    }

    @Test
    fun `nothing is sent when nothing was asked`() {
        deletion.delete("secret pass")
        assertEquals(emptyList<Any>(), asked)
        assertEquals(DeletionState(), state)
    }

    @Test
    fun `entries of a log that stays upload first`() {
        deletion.ask(view("sam", alex, sam))
        waiting = 1
        deletion.delete("secret pass")
        assertEquals("1 change has not uploaded yet. Delete your account once it has.", state.message)
        waiting = 2
        deletion.delete("secret pass")
        assertEquals("2 changes have not uploaded yet. Delete your account once they have.", state.message)
        assertEquals(false, state.busy)
        assertEquals(emptyList<Any>(), asked)
        waiting = 0
        deletion.delete("secret pass")
        assertEquals(1, asked.size)
    }

    @Test
    fun `entries of a log that goes do not hold the deletion back`() {
        deletion.ask(view("alex", alex))
        waiting = 2
        deletion.delete("secret pass")
        assertEquals(1, asked.size)
    }

    @Test
    fun `a wrong password says so and leaves the question open`() {
        next = AccountResult.WRONG_PAIR
        deletion.ask(null)
        deletion.delete("wrong pass")
        assertEquals(DeletionState(deletionQuestion(null), "That isn't your password."), state)
    }

    @Test
    fun `a family that changed meanwhile is said so`() {
        next = AccountResult.FAMILY_CHANGED
        deletion.ask(view("alex", alex, sam))
        deletion.delete("secret pass")
        assertEquals(
            "Someone joined or left your family just now, so nothing was deleted. Close this and try again.",
            state.message,
        )
    }

    @Test
    fun `without a connection it says one is needed`() {
        next = AccountResult.OFFLINE
        deletion.ask(null)
        deletion.delete("secret pass")
        assertEquals("You need a connection for this. Check it and try again.", state.message)
    }

    @Test
    fun `while the server is asked a second tap and Cancel wait`() {
        hold = CompletableDeferred()
        deletion.ask(null)
        deletion.delete("secret pass")
        assertEquals(DeletionState(deletionQuestion(null), busy = true), state)
        deletion.delete("secret pass")
        deletion.cancel()
        assertEquals(1, asked.size)
        assertEquals(DeletionState(deletionQuestion(null), busy = true), state)
        next = AccountResult.FAILED
        hold?.complete(Unit)
        assertEquals("Something went wrong. Please try again.", state.message)
    }

    @Test
    fun `it closes when the account is gone`() {
        deletion.ask(null)
        deletion.delete("secret pass")
        assertEquals(DeletionState(), state)
    }

    @Test
    fun `an answer that arrives after a sign-out is dropped`() {
        next = AccountResult.OFFLINE
        hold = CompletableDeferred()
        deletion.ask(null)
        deletion.delete("secret pass")
        deletion.forget()
        assertEquals(DeletionState(), state)
        hold?.complete(Unit)
        assertEquals(DeletionState(), state)
    }

    @Test
    fun `an account without a password is asked to sign in with Google again`() {
        googleOnly = true
        deletion.ask(view("alex", alex, sam))
        assertEquals(DeletionState(deletionQuestion(view("alex", alex, sam)), byGoogle = true), state)
        deletion.deleteWithGoogle(GoogleSignIn("token", "nonce"))
        assertEquals(listOf(GoogleSignIn("token", "nonce") to false), asked)
        assertEquals(DeletionState(), state)
    }

    @Test
    fun `closing Google's sheet deletes nothing and leaves the question open`() {
        googleOnly = true
        deletion.ask(null)
        deletion.deleteWithGoogle(GoogleUnavailable)
        assertEquals("Google sign-in isn't available on this phone.", state.message)
        deletion.deleteWithGoogle(GoogleClosed)
        assertEquals(DeletionState(deletionQuestion(null), byGoogle = true), state)
        assertEquals(emptyList<Any>(), asked)
    }

    @Test
    fun `a different Google account deletes nothing, and the question still asks for Google`() {
        googleOnly = true
        next = AccountResult.OTHER_ACCOUNT
        deletion.ask(null)
        deletion.deleteWithGoogle(GoogleSignIn("token", "nonce"))
        val message = "That is a different Google account. Choose the one you use for NestBaby."
        assertEquals(DeletionState(deletionQuestion(null), message, byGoogle = true), state)
    }

    @Test
    fun `an answer from Google's sheet after the question closed deletes nothing`() {
        deletion.deleteWithGoogle(GoogleSignIn("token", "nonce"))
        deletion.deleteWithGoogle(GoogleUnavailable)
        assertEquals(emptyList<Any>(), asked)
        assertEquals(DeletionState(), state)
    }

    @Test
    fun `while the server is asked, another answer from Google's sheet waits`() {
        googleOnly = true
        hold = CompletableDeferred()
        deletion.ask(null)
        deletion.deleteWithGoogle(GoogleSignIn("token", "nonce"))
        deletion.deleteWithGoogle(GoogleSignIn("token", "nonce"))
        deletion.deleteWithGoogle(GoogleUnavailable)
        assertEquals(1, asked.size)
        assertEquals(DeletionState(deletionQuestion(null), busy = true, byGoogle = true), state)
    }
}
