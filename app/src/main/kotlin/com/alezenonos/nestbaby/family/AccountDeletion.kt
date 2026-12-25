package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.account.AccountResult
import com.alezenonos.nestbaby.account.GoogleAnswer
import com.alezenonos.nestbaby.account.GoogleSignIn
import com.alezenonos.nestbaby.account.PasswordProof
import com.alezenonos.nestbaby.account.Proof
import com.alezenonos.nestbaby.account.messageFor
import com.alezenonos.nestbaby.sync.PendingUploads
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

private const val DELETE_TITLE = "Delete your account?"
private const val NEED_PASSWORD = "Enter your password."
private const val NOT_YOUR_PASSWORD = "That isn't your password."

/** What someone reads before deleting their account; [deletesLog] when their family's log goes with it. */
data class DeletionQuestion(
    val title: String,
    val text: String,
    val deletesLog: Boolean,
)

/**
 * The [question] on screen, null when none is, the line under it, whether the server is being asked, and
 * whether the account is proved [byGoogle], as one without a password is.
 */
data class DeletionState(
    val question: DeletionQuestion? = null,
    val message: String? = null,
    val busy: Boolean = false,
    val byGoogle: Boolean = false,
)

/** What the signed-in person of [view] is asked, or someone without a family when it is null. */
fun deletionQuestion(view: FamilyView?): DeletionQuestion {
    val account = "Your account and name go for good."
    val noUndo = "This cannot be undone."
    val baby = view?.childName
    // A guest's phone holds no parent, so "no other parent" says nothing there.
    val other = view?.members?.firstOrNull { it.userId != view.userId && !it.isGuest }
    return when {
        view == null -> {
            val stays = "Anything you logged in a family you left stays there without your name."
            DeletionQuestion(DELETE_TITLE, "$account $stays $noUndo", deletesLog = false)
        }
        !view.isGuest && other == null -> {
            val goes =
                "You are the only parent, so $baby's profile, everything logged and every memory go for good, " +
                    "with your account."
            val guests = if (view.members.any { it.isGuest }) " Your guests lose the log too." else ""
            val text = "$goes$guests To keep the log, save a copy first. $noUndo"
            DeletionQuestion("Delete your account and $baby's log?", text, deletesLog = true)
        }
        view.isOwner -> {
            val stays =
                "${other?.displayName} becomes the owner and keeps $baby's log. What you logged stays in it, " +
                    "shown as \"Someone\"."
            DeletionQuestion(DELETE_TITLE, "$account $stays $noUndo", deletesLog = false)
        }
        else -> {
            val stays = "What you logged stays in $baby's log, shown as \"Someone\"."
            DeletionQuestion(DELETE_TITLE, "$account $stays $noUndo", deletesLog = false)
        }
    }
}

/**
 * Deleting the signed-in account (delete account design). The server is told what the person read, so
 * a family that changed in between is refused rather than losing, or keeping, a log against their
 * word. Once the account is gone the session ends and the phone's copy is cleared as on any sign-out.
 *
 * @param pending how many of this phone's changes still wait to upload.
 * @param scope where the server is asked; it outlives a screen rotation.
 * @param googleOnly whether the signed-in account has no password, only Google.
 * @param send deletes the account on the server with the proof just given that it is theirs.
 */
class AccountDeletion(
    private val pending: PendingUploads,
    private val scope: CoroutineScope,
    private val googleOnly: () -> Boolean,
    private val send: suspend (proof: Proof, deletesLog: Boolean) -> AccountResult,
) {
    private val states = MutableStateFlow(DeletionState())
    val state: StateFlow<DeletionState> = states

    // Counts requests and sign-outs, so an answer asked for before a sign-out is not written after it.
    private val turn = AtomicInteger()

    /** Asks the person of [view], null without a family. */
    fun ask(view: FamilyView?) {
        states.value = DeletionState(deletionQuestion(view), byGoogle = googleOnly())
    }

    /** Closes the question; not while the server is asked, when the account may already be gone. */
    fun cancel() {
        if (!states.value.busy) states.value = DeletionState()
    }

    /** Deletes the account and closes the question, or says why not and leaves it open. */
    fun delete(password: String) {
        val question = states.value.question
        when {
            question == null || states.value.busy -> Unit
            password.isEmpty() -> states.update { it.copy(message = NEED_PASSWORD) }
            else -> start(question, PasswordProof(password))
        }
    }

    /** Deletes the account once its Google account was chosen again, or says why the sheet could not ask. */
    fun deleteWithGoogle(answer: GoogleAnswer) {
        val question = states.value.question
        when {
            question == null || states.value.busy -> Unit
            answer is GoogleSignIn -> start(question, answer)
            else -> states.update { it.copy(message = messageFor(answer)) }
        }
    }

    private fun start(
        question: DeletionQuestion,
        proof: Proof,
    ) {
        val mine = turn.incrementAndGet()
        states.update { it.copy(message = null, busy = true) }
        scope.launch {
            // What this phone still holds matters only to a log that stays.
            val waiting = if (question.deletesLog) 0 else pending.pendingCount()
            val message =
                if (waiting > 0) waitToDeleteAccount(waiting) else said(send(proof, question.deletesLog))
            if (turn.get() == mine) {
                states.update { if (message == null) DeletionState() else it.copy(message = message, busy = false) }
            }
        }
    }

    /** Closes the question and drops any answer still to come, for the phone's next person. */
    fun forget() {
        turn.incrementAndGet()
        states.value = DeletionState()
    }

    private fun said(result: AccountResult): String? =
        when (result) {
            AccountResult.WRONG_PAIR -> NOT_YOUR_PASSWORD
            else -> messageFor(result)
        }
}

private fun waitToDeleteAccount(count: Int): String =
    if (count == 1) {
        "1 change has not uploaded yet. Delete your account once it has."
    } else {
        "$count changes have not uploaded yet. Delete your account once they have."
    }
