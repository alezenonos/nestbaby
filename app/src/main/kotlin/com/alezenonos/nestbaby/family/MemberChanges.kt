package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.sync.PendingUploads
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/** What the Family tab says after a remove or a leave failed, and whether the server is being asked. */
data class MemberChangeState(
    val message: String? = null,
    val busy: Boolean = false,
)

/**
 * Ending a membership: the owner removes a member, or a parent or guest leaves (guest accounts
 * design). Nothing is changed on the phone: the family's rows go, or the member's row goes, when
 * the next sync brings the server's answer.
 *
 * A leave waits while this phone has changes still to upload: the server refuses a change from
 * someone who has left, and "what you logged stays" would not hold. A member the owner removes can
 * still lose what their own phone had not sent.
 *
 * @param pending how many of this phone's changes still wait to upload.
 * @param scope where the server is asked; it outlives a screen rotation.
 */
class MemberChanges(
    private val service: FamilyService,
    private val pending: PendingUploads,
    private val scope: CoroutineScope,
) {
    private val states = MutableStateFlow(MemberChangeState())
    val state: StateFlow<MemberChangeState> = states

    /** The signed-in member changing their own name. */
    val name = NameChange(scope, service::setDisplayName)

    // Counts requests and sign-outs, so an answer asked for before a sign-out is not written after it.
    private val turn = AtomicInteger()

    /** Removes the member with [userId] from the caller's family. Owner only. */
    fun remove(userId: String) = ask { messageFor(service.removeMember(userId)) }

    /** Takes the signed-in parent or guest out of their family. */
    fun leave() =
        ask {
            val waiting = pending.pendingCount()
            if (waiting > 0) waitToLeave(waiting) else messageFor(service.leaveFamily())
        }

    /** Forgets what was said, for the next person to sign in on this phone. */
    fun forget() {
        turn.incrementAndGet()
        states.value = MemberChangeState()
        name.forget()
    }

    private fun ask(call: suspend () -> String?) {
        if (states.value.busy) return
        val mine = turn.incrementAndGet()
        states.value = MemberChangeState(busy = true)
        scope.launch {
            val message = call()
            if (turn.get() == mine) states.value = MemberChangeState(message)
        }
    }
}

/** What a parent or guest reads when leaving has to wait for [count] changes to upload. */
fun waitToLeave(count: Int): String =
    if (count == 1) {
        "1 change has not uploaded yet. Leave once it has."
    } else {
        "$count changes have not uploaded yet. Leave once they have."
    }

/** What the owner is asked before removing [name] from the family of [childName]. */
fun removeQuestion(
    name: String,
    childName: String,
): String = "Remove $name from the family? They stop seeing $childName's log. What they logged stays."

/** What a parent or guest is asked before leaving the family of [childName]. */
fun leaveQuestion(childName: String): String =
    "Leave this family? $childName's log goes from this phone. What you logged stays with the family. " +
        "To come back you need a new invite."
