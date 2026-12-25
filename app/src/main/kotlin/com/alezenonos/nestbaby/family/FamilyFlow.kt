package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.logbook.Sex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

private const val BAD_CODE = "This code doesn't work. Ask for a new one."
private const val IN_FAMILY = "You are already in a family."

/** What the parent reads after [result]; null when there is nothing to say. */
internal fun messageFor(result: FamilyResult): String? =
    when (result) {
        FamilyResult.DONE -> null
        FamilyResult.BAD_CODE -> BAD_CODE
        FamilyResult.TOO_MANY -> "Too many tries. Wait an hour and try again."
        FamilyResult.ALREADY_IN_FAMILY -> IN_FAMILY
        FamilyResult.NOT_OWNER -> "Only the parent who created the family can make an invite code."
        FamilyResult.TWO_PARENTS -> "This family already has two parents."
        FamilyResult.NEEDS_RELATIONSHIP -> "Say who you are to the baby."
        FamilyResult.NOT_EMPTY ->
            "Something is logged in this family or someone else is in it, so it was not deleted."
        FamilyResult.OFFLINE -> "You need a connection for this. Check it and try again."
        FamilyResult.FAILED -> "Something went wrong. Please try again."
    }

/** The baby as a file from another app has them; null is what it does not say. */
data class FoundBaby(
    val name: String?,
    val born: LocalDate?,
    val sex: Sex?,
)

/** One of the screens between signing in and the family's log. */
sealed interface FamilyStep {
    /** Create the baby's profile, or join with an invite code. */
    data object Choice : FamilyStep

    data object Profile : FamilyStep

    /** The baby's profile filled in from a file, for the parent to check; its records come in afterwards. */
    data class FoundProfile(
        val baby: FoundBaby,
    ) : FamilyStep

    data object Join : FamilyStep

    /** The guest says who they are to the baby, to join with [code], which does not say. */
    data class WhoAreYou(
        val code: String,
    ) : FamilyStep

    /** The owner says who the guest they are inviting to [familyId] is, or leaves it to the guest. */
    data class InviteGuest(
        val familyId: String,
    ) : FamilyStep

    /**
     * Invite the other parent to [familyId], or a guest when [guest] is set; [code] is null until
     * one is created. [firstTime] is right after the baby's profile, when the parent can skip.
     * [relationship] is who the owner said the guest is; null leaves it to the guest.
     */
    data class Invite(
        val familyId: String,
        val code: String?,
        val firstTime: Boolean,
        val guest: Boolean = false,
        val relationship: Relationship? = null,
    ) : FamilyStep

    /** Nothing more to ask: the family's log shows as soon as the phone has it. */
    data object Settling : FamilyStep
}

/** Whether the step shows over the tabs of a parent already in a family, not instead of them. */
val FamilyStep.overTabs: Boolean get() = this is FamilyStep.Invite || this is FamilyStep.InviteGuest

/** The screen showing, the line under its fields, and whether the server is being asked. */
data class FamilyState(
    val step: FamilyStep,
    val message: String? = null,
    val busy: Boolean = false,
)

/**
 * The logic of the family screens: checks what was typed, asks [service], and says which screen
 * and message follow (accounts and family design, "What a parent sees").
 *
 * @param scope where the server is asked; it outlives a screen rotation, so a request is not lost.
 * @param today the current date, which a birth date cannot be after.
 */
class FamilyFlow(
    private val service: FamilyService,
    private val scope: CoroutineScope,
    val today: () -> LocalDate,
) {
    private val states = MutableStateFlow(FamilyState(FamilyStep.Choice))
    val state: StateFlow<FamilyState> = states

    // Counts screen changes and requests, so an answer can tell whether it is still the newest.
    private val turn = AtomicInteger()

    /** Moves to [step], as when the parent taps a button or goes back. */
    fun show(step: FamilyStep) {
        turn.incrementAndGet()
        states.value = FamilyState(step)
    }

    /**
     * Called when the tabs are showing: the screens go back to the choice, ready for the next
     * parent without a family. An open invite screen stays, and so does a request still waiting
     * for its answer, which may yet lead to the invite screen.
     */
    fun tabsShowing() {
        val now = states.value
        if (!now.busy && !now.step.overTabs) show(FamilyStep.Choice)
    }

    /**
     * Creates the family with its baby; [born] is null until the parent has picked the birth date, and
     * [sex] when they left it out. A baby found in a file goes on to the family's log, where the file is
     * brought in before anyone is invited.
     */
    fun saveProfile(
        name: String,
        born: LocalDate?,
        sex: Sex?,
    ) {
        val found = states.value.step is FamilyStep.FoundProfile
        val problem = babyProblem(name, born, today())
        if (problem != null || born == null) return say(problem)
        ask({ createFamily(name.trim(), born, sex) }) { answer ->
            val familyId = answer.value
            if (answer.result == FamilyResult.DONE && familyId != null) {
                show(if (found) FamilyStep.Settling else FamilyStep.Invite(familyId, code = null, firstTime = true))
            } else {
                say(messageFor(answer.result))
            }
        }
    }

    /** Creates an invite code for the family on the invite screen, withdrawing any earlier one. */
    fun createCode() {
        val invite = states.value.step as? FamilyStep.Invite ?: return
        ask({ createInvitation(invite.familyId, invite.guest, invite.relationship?.key) }) { answer ->
            if (answer.result == FamilyResult.DONE && answer.value != null) {
                show(invite.copy(code = answer.value))
            } else {
                say(messageFor(answer.result))
            }
        }
    }

    /** Leaves the invite screen for the family's log. */
    fun finish() = show(FamilyStep.Settling)

    /**
     * The owner picked who the guest is on the guest pick screen: on to the invite screen for a
     * guest code that carries [relationship]. Null leaves it to the guest to say when they join.
     */
    fun inviteGuestAs(relationship: Relationship?) {
        val pick = states.value.step as? FamilyStep.InviteGuest ?: return
        show(FamilyStep.Invite(pick.familyId, code = null, firstTime = false, guest = true, relationship))
    }

    fun join(code: String) {
        // A code of the wrong shape reads the same as a wrong one, and costs none of the server's tries.
        val cleanCode = cleanInviteCode(code) ?: return say(BAD_CODE)
        joinWith(cleanCode, relationship = null)
    }

    /** The guest picked who they are on the who-are-you screen: joins with its code. */
    fun joinAs(relationship: Relationship) {
        val asking = states.value.step as? FamilyStep.WhoAreYou ?: return
        joinWith(asking.code, relationship)
    }

    private fun joinWith(
        code: String,
        relationship: Relationship?,
    ) {
        ask({ FamilyAnswer(join(code, relationship?.key)) }) { answer ->
            when (answer.result) {
                FamilyResult.DONE -> show(FamilyStep.Settling)
                FamilyResult.NEEDS_RELATIONSHIP -> show(FamilyStep.WhoAreYou(code))
                FamilyResult.ALREADY_IN_FAMILY -> say("You are already in a family, so the code was not used.")
                else -> say(messageFor(answer.result))
            }
        }
    }

    private fun say(message: String?) {
        states.update { it.copy(message = message) }
    }

    /**
     * Asks the server, marking the screen busy meanwhile, then hands the answer to [then]. One
     * request at a time; an answer is dropped if the parent has moved to another screen since, even
     * if they came back and asked again.
     */
    private fun ask(
        call: suspend FamilyService.() -> FamilyAnswer,
        then: (FamilyAnswer) -> Unit,
    ) {
        if (states.value.busy) return
        val mine = turn.incrementAndGet()
        states.update { it.copy(busy = true) }
        scope.launch {
            val answer = service.call()
            if (turn.get() != mine) return@launch
            states.update { it.copy(busy = false) }
            then(answer)
        }
    }
}
