package com.alezenonos.nestbaby.family

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.concurrent.atomic.AtomicInteger

/**
 * The family's live invite as the owner's phone last heard: when it ends, a line if a cancel failed,
 * whether the server has answered at all since the parent signed in, and [forWhom] the code is, as
 * [FamilyService.inviteFor] says it; null when the server did not say.
 */
data class InviteState(
    val endsAt: Instant? = null,
    val message: String? = null,
    val heard: Boolean = false,
    val forWhom: String? = null,
)

/**
 * Whether the family has a live invite code, for its owner's Family tab, and withdrawing it. The
 * code itself is never read back: it was shown once when it was made.
 *
 * @param scope where the server is asked; it outlives a screen rotation.
 */
class InviteStatus(
    private val service: FamilyService,
    private val scope: CoroutineScope,
) {
    private val states = MutableStateFlow(InviteState())
    val state: StateFlow<InviteState> = states

    // Counts cancels and sign-outs, so an answer asked for before one is not written after it.
    private val turn = AtomicInteger()

    /** Asks the server about [familyId]'s invite. Without an answer the last known state stays. */
    fun check(familyId: String) {
        val mine = turn.get()
        scope.launch {
            val answer = service.inviteStatus(familyId)
            if (answer.result != FamilyResult.DONE) return@launch
            val ends = endOf(answer.value)
            // The code works whether or not the server can say whom it is for.
            val whom = ends?.let { service.inviteFor(familyId).value }
            if (turn.get() == mine) states.value = InviteState(ends, heard = true, forWhom = whom)
        }
    }

    /** Withdraws [familyId]'s invite, so its code stops working. */
    fun cancel(familyId: String) {
        val mine = turn.incrementAndGet()
        scope.launch {
            val result = service.cancelInvite(familyId)
            if (turn.get() != mine) return@launch
            val withdrawn = result == FamilyResult.DONE
            states.update { if (withdrawn) InviteState(heard = true) else it.copy(message = messageFor(result)) }
        }
    }

    /** Forgets what was heard, for the next parent to sign in on this phone. */
    fun forget() {
        turn.incrementAndGet()
        states.value = InviteState()
    }

    private fun endOf(text: String?): Instant? =
        try {
            text?.let { OffsetDateTime.parse(it).toInstant() }
        } catch (_: DateTimeParseException) {
            null
        }
}

private const val HALF_HOUR = 30L

/**
 * The line on the owner's Family tab while an invite works; null once it has ended. The time left is to the
 * nearest hour, so a new code says the 72 hours it was given. [forWhom] is who can use the code
 * ([InviteState.forWhom]).
 */
fun inviteLine(
    endsAt: Instant,
    now: Instant,
    forWhom: String? = null,
): String? {
    val left = Duration.between(now, endsAt)
    val hours = left.plusMinutes(HALF_HOUR).toHours()
    val time =
        when {
            left <= Duration.ZERO -> return null
            left < Duration.ofHours(1) -> "under an hour"
            hours == 1L -> "1 hour"
            else -> "$hours hours"
        }
    val guest = relationshipLabel(forWhom)?.lowercase()
    val whom =
        when {
            forWhom == "parent" -> "for the other parent"
            forWhom == "guest" -> "for a guest"
            guest != null -> "for a guest ($guest)"
            else -> "active"
        }
    return "Invite code $whom · ends in $time"
}
