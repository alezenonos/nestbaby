package com.alezenonos.nestbaby.family

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyFlowTest {
    /** Records what the screens asked the server for, and answers with [next]. */
    private class FakeService(
        var next: FamilyAnswer = FamilyAnswer(FamilyResult.DONE),
    ) : FamilyService {
        val calls = mutableListOf<String>()
        var hold: CompletableDeferred<Unit>? = null

        private suspend fun answer(call: String): FamilyAnswer {
            calls += call
            val mine = next
            hold?.await()
            return mine
        }

        override suspend fun createFamily(
            childName: String,
            birthDate: LocalDate,
        ) = answer("createFamily $childName $birthDate")

        override suspend fun createInvitation(
            familyId: String,
            guest: Boolean,
        ) = answer("createInvitation $familyId")

        override suspend fun join(code: String) = answer("join $code").result

        override suspend fun inviteStatus(familyId: String) = answer("inviteStatus $familyId")

        override suspend fun cancelInvite(familyId: String) = answer("cancelInvite $familyId").result
    }

    private val service = FakeService()
    private val today = LocalDate.of(2026, 12, 19)
    private val flow = FamilyFlow(service, CoroutineScope(UnconfinedTestDispatcher())) { today }
    private val state get() = flow.state.value

    @Test
    fun `starts on the choice with no message`() {
        assertEquals(FamilyState(FamilyStep.Choice), state)
    }

    @Test
    fun `saving the baby's profile sends cleaned details and moves to the invite screen`() {
        service.next = FamilyAnswer(FamilyResult.DONE, "fam-1")
        flow.show(FamilyStep.Profile)
        flow.saveProfile(" Mia ", "05-11-2026")
        assertEquals(listOf("createFamily Mia 2026-11-05"), service.calls)
        assertEquals(FamilyState(FamilyStep.Invite("fam-1", code = null, firstTime = true)), state)
    }

    @Test
    fun `a missing baby name is said without asking the server`() {
        flow.show(FamilyStep.Profile)
        flow.saveProfile("  ", "05-11-2026")
        assertEquals(FamilyState(FamilyStep.Profile, "Enter your baby's name."), state)
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `a birth date that is wrong or in the future is said without asking the server`() {
        flow.show(FamilyStep.Profile)
        flow.saveProfile("Mia", "20-12-2026")
        val message = "Enter the birth date as day-month-year, like 05-11-2026. It can't be in the future."
        assertEquals(FamilyState(FamilyStep.Profile, message), state)
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `a parent already in a family is told so when saving a profile`() {
        service.next = FamilyAnswer(FamilyResult.ALREADY_IN_FAMILY)
        flow.show(FamilyStep.Profile)
        flow.saveProfile("Mia", "05-11-2026")
        assertEquals(FamilyState(FamilyStep.Profile, "You are already in a family."), state)
    }

    @Test
    fun `saving a profile offline says a connection is needed`() {
        service.next = FamilyAnswer(FamilyResult.OFFLINE)
        flow.show(FamilyStep.Profile)
        flow.saveProfile("Mia", "05-11-2026")
        assertEquals(FamilyState(FamilyStep.Profile, "You need a connection for this. Check it and try again."), state)
    }

    @Test
    fun `creating a code shows it on the invite screen`() {
        service.next = FamilyAnswer(FamilyResult.DONE, "ABCDEFGHJK")
        flow.show(FamilyStep.Invite("fam-1", code = null, firstTime = false))
        flow.createCode()
        assertEquals(listOf("createInvitation fam-1"), service.calls)
        assertEquals(FamilyState(FamilyStep.Invite("fam-1", code = "ABCDEFGHJK", firstTime = false)), state)
    }

    @Test
    fun `a family with two parents is told why it gets no parent code`() {
        service.next = FamilyAnswer(FamilyResult.TWO_PARENTS)
        val invite = FamilyStep.Invite("fam-1", code = null, firstTime = false)
        flow.show(invite)
        flow.createCode()
        assertEquals(FamilyState(invite, "This family already has two parents."), state)
    }

    @Test
    fun `only the owner can create a code`() {
        service.next = FamilyAnswer(FamilyResult.NOT_OWNER)
        val invite = FamilyStep.Invite("fam-1", code = null, firstTime = false)
        flow.show(invite)
        flow.createCode()
        assertEquals(FamilyState(invite, "Only the parent who created the family can make an invite code."), state)
    }

    @Test
    fun `creating a code does nothing away from the invite screen`() {
        flow.createCode()
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `leaving the invite screen waits for the family's log`() {
        flow.show(FamilyStep.Invite("fam-1", code = null, firstTime = true))
        flow.finish()
        assertEquals(FamilyState(FamilyStep.Settling), state)
    }

    @Test
    fun `joining sends the code without spaces in capitals and then waits for the family's log`() {
        flow.show(FamilyStep.Join)
        flow.join("abcde fghjk")
        assertEquals(listOf("join ABCDEFGHJK"), service.calls)
        assertEquals(FamilyState(FamilyStep.Settling), state)
    }

    @Test
    fun `a code of the wrong shape gets the same message as a wrong code, without using an attempt`() {
        flow.show(FamilyStep.Join)
        flow.join("ABC")
        assertEquals(FamilyState(FamilyStep.Join, "This code doesn't work. Ask for a new one."), state)
        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `a wrong, used, withdrawn or expired code gets one message`() {
        service.next = FamilyAnswer(FamilyResult.BAD_CODE)
        flow.show(FamilyStep.Join)
        flow.join("ABCDEFGHJK")
        assertEquals(FamilyState(FamilyStep.Join, "This code doesn't work. Ask for a new one."), state)
    }

    @Test
    fun `too many wrong codes asks the parent to wait`() {
        service.next = FamilyAnswer(FamilyResult.TOO_MANY)
        flow.show(FamilyStep.Join)
        flow.join("ABCDEFGHJK")
        assertEquals(FamilyState(FamilyStep.Join, "Too many tries. Wait an hour and try again."), state)
    }

    @Test
    fun `a parent already in a family is told the code was not used`() {
        service.next = FamilyAnswer(FamilyResult.ALREADY_IN_FAMILY)
        flow.show(FamilyStep.Join)
        flow.join("ABCDEFGHJK")
        assertEquals(FamilyState(FamilyStep.Join, "You are already in a family, so the code was not used."), state)
    }

    @Test
    fun `an unexpected failure asks the parent to try again`() {
        service.next = FamilyAnswer(FamilyResult.FAILED)
        flow.show(FamilyStep.Join)
        flow.join("ABCDEFGHJK")
        assertEquals(FamilyState(FamilyStep.Join, "Something went wrong. Please try again."), state)
    }

    @Test
    fun `the screen is busy while the server is asked, and a second request is not sent`() {
        service.hold = CompletableDeferred()
        flow.show(FamilyStep.Join)
        flow.join("ABCDEFGHJK")
        flow.join("ABCDEFGHJK")
        assertEquals(FamilyState(FamilyStep.Join, busy = true), state)
        assertEquals(listOf("join ABCDEFGHJK"), service.calls)
    }

    @Test
    fun `an answer that arrives after the parent moved to another screen changes nothing`() {
        val hold = CompletableDeferred<Unit>()
        service.hold = hold
        flow.show(FamilyStep.Join)
        flow.join("ABCDEFGHJK")
        flow.show(FamilyStep.Choice)
        hold.complete(Unit)
        assertEquals(FamilyState(FamilyStep.Choice), state)
    }

    @Test
    fun `moving to another screen clears the message`() {
        flow.show(FamilyStep.Join)
        flow.join("ABC")
        flow.show(FamilyStep.Choice)
        assertEquals(FamilyState(FamilyStep.Choice), state)
    }

    @Test
    fun `server refusals map to results`() {
        assertEquals(FamilyResult.DONE, resultForJoinRefusal(null))
        assertEquals(FamilyResult.BAD_CODE, resultForJoinRefusal("invitation is not valid"))
        assertEquals(FamilyResult.TOO_MANY, resultForJoinRefusal("too many attempts"))
        assertEquals(FamilyResult.FAILED, resultForJoinRefusal("something new"))
        assertEquals(FamilyResult.ALREADY_IN_FAMILY, resultForError("already in a family"))
        assertEquals(FamilyResult.NOT_OWNER, resultForError("only the family owner can invite"))
        assertEquals(FamilyResult.TWO_PARENTS, resultForError("the family already has two parents"))
        assertEquals(FamilyResult.FAILED, resultForError("not signed in"))
        assertEquals(FamilyResult.FAILED, resultForError(null))
    }

    @Test
    fun `after leaving and reopening a screen only the newest request's answer counts`() {
        val invite = FamilyStep.Invite("fam-1", code = null, firstTime = false)
        val first = CompletableDeferred<Unit>()
        val second = CompletableDeferred<Unit>()
        service.hold = first
        service.next = FamilyAnswer(FamilyResult.DONE, "AAAAAAAAAA")
        flow.show(invite)
        flow.createCode()
        flow.show(FamilyStep.Choice)
        flow.show(invite)
        service.hold = second
        service.next = FamilyAnswer(FamilyResult.DONE, "BBBBBBBBBB")
        flow.createCode()
        // The server withdrew the first code when it made the second, so the first must not show.
        first.complete(Unit)
        assertEquals(FamilyState(invite, busy = true), state)
        second.complete(Unit)
        assertEquals(FamilyState(invite.copy(code = "BBBBBBBBBB")), state)
    }

    @Test
    fun `the tabs appearing puts the screens back to the choice for next time`() {
        flow.show(FamilyStep.Settling)
        flow.tabsShowing()
        assertEquals(FamilyState(FamilyStep.Choice), state)
    }

    @Test
    fun `the tabs appearing leaves an open invite screen alone`() {
        val invite = FamilyStep.Invite("fam-1", code = "ABCDEFGHJK", firstTime = false)
        flow.show(invite)
        flow.tabsShowing()
        assertEquals(FamilyState(invite), state)
    }

    @Test
    fun `the tabs appearing before the profile's answer still leads to the invite screen`() {
        val hold = CompletableDeferred<Unit>()
        service.hold = hold
        service.next = FamilyAnswer(FamilyResult.DONE, "fam-1")
        flow.show(FamilyStep.Profile)
        flow.saveProfile("Mia", "05-11-2026")
        // The phone can receive the new family before the server's answer to creating it.
        flow.tabsShowing()
        hold.complete(Unit)
        assertEquals(FamilyState(FamilyStep.Invite("fam-1", code = null, firstTime = true)), state)
    }
}
