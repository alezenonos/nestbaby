package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.logbook.Sex
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class InviteStatusTest {
    private class FakeService : FamilyService {
        var status = FamilyAnswer(FamilyResult.DONE)
        var cancel = FamilyResult.DONE
        var forWhom = FamilyAnswer(FamilyResult.FAILED)
        val calls = mutableListOf<String>()

        override suspend fun createFamily(
            childName: String,
            birthDate: LocalDate,
            sex: Sex?,
        ) = error("not used")

        override suspend fun createInvitation(
            familyId: String,
            guest: Boolean,
            relationship: String?,
        ) = error("not used")

        override suspend fun join(
            code: String,
            relationship: String?,
        ) = error("not used")

        override suspend fun removeMember(userId: String) = error("not used")

        override suspend fun leaveFamily() = error("not used")

        override suspend fun deleteFamily() = error("not used")

        override suspend fun setDisplayName(name: String) = error("not used")

        var hold: CompletableDeferred<Unit>? = null

        override suspend fun inviteStatus(familyId: String): FamilyAnswer {
            calls += "inviteStatus $familyId"
            val mine = status
            hold?.await()
            return mine
        }

        override suspend fun inviteFor(familyId: String): FamilyAnswer {
            calls += "inviteFor $familyId"
            return forWhom
        }

        override suspend fun cancelInvite(familyId: String): FamilyResult {
            calls += "cancelInvite $familyId"
            return cancel
        }
    }

    private val service = FakeService()
    private val invite = InviteStatus(service, CoroutineScope(UnconfinedTestDispatcher()))
    private val state get() = invite.state.value
    private val ends = Instant.parse("2026-12-22T10:00:00Z")

    @Test
    fun `nothing is known before the server is asked`() {
        assertEquals(InviteState(), state)
    }

    @Test
    fun `a live invite shows when it ends, as the server writes the time`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        invite.check("fam")
        assertEquals(listOf("inviteStatus fam", "inviteFor fam"), service.calls)
        assertEquals(InviteState(endsAt = ends, heard = true), state)
    }

    @Test
    fun `no live invite shows nothing`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        invite.check("fam")
        service.status = FamilyAnswer(FamilyResult.DONE, null)
        invite.check("fam")
        assertEquals(InviteState(heard = true), state)
    }

    @Test
    fun `offline, the last known invite stays and nothing is said`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        invite.check("fam")
        service.status = FamilyAnswer(FamilyResult.OFFLINE)
        invite.check("fam")
        assertEquals(InviteState(endsAt = ends, heard = true), state)
    }

    @Test
    fun `offline from the start, the phone has not heard, so the screen knows to ask again`() {
        service.status = FamilyAnswer(FamilyResult.OFFLINE)
        invite.check("fam")
        assertEquals(InviteState(heard = false), state)
    }

    @Test
    fun `a time the phone cannot read shows nothing`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "soon")
        invite.check("fam")
        assertEquals(InviteState(heard = true), state)
    }

    @Test
    fun `cancelling withdraws the invite`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        invite.check("fam")
        invite.cancel("fam")
        assertEquals(listOf("inviteStatus fam", "inviteFor fam", "cancelInvite fam"), service.calls)
        assertEquals(InviteState(heard = true), state)
    }

    @Test
    fun `a cancel that does not get through keeps the invite and says why`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        invite.check("fam")
        service.cancel = FamilyResult.OFFLINE
        invite.cancel("fam")
        assertEquals(
            InviteState(ends, "You need a connection for this. Check it and try again.", heard = true),
            state,
        )
    }

    @Test
    fun `the message goes once the invite is checked again`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        service.cancel = FamilyResult.FAILED
        invite.cancel("fam")
        assertEquals("Something went wrong. Please try again.", state.message)
        invite.check("fam")
        assertNull(state.message)
    }

    @Test
    fun `signing out forgets the invite`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        invite.check("fam")
        invite.forget()
        assertEquals(InviteState(), state)
    }

    @Test
    fun `an answer that arrives after a cancel or a sign-out does not bring the invite back`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        val slow = CompletableDeferred<Unit>()
        service.hold = slow
        invite.check("fam")
        invite.cancel("fam")
        slow.complete(Unit)
        assertEquals(InviteState(heard = true), state)

        val slower = CompletableDeferred<Unit>()
        service.hold = slower
        invite.check("fam")
        invite.forget()
        slower.complete(Unit)
        assertEquals(InviteState(), state)
    }

    // Issue 151: a code that lasts 72 hours said "ends in 2 days" the moment it was made.
    @Test
    fun `the line says how long the invite still works, to the nearest hour`() {
        fun line(left: Duration) = inviteLine(ends, ends.minus(left))
        assertEquals("Invite code active · ends in 72 hours", line(Duration.ofHours(72)))
        assertEquals("Invite code active · ends in 72 hours", line(Duration.ofHours(72).minusSeconds(20)))
        assertEquals("Invite code active · ends in 48 hours", line(Duration.ofHours(48)))
        assertEquals("Invite code active · ends in 24 hours", line(Duration.ofHours(23).plusMinutes(30)))
        assertEquals("Invite code active · ends in 23 hours", line(Duration.ofHours(23).plusMinutes(29)))
        assertEquals("Invite code active · ends in 2 hours", line(Duration.ofMinutes(90)))
        assertEquals("Invite code active · ends in 1 hour", line(Duration.ofMinutes(89)))
        assertEquals("Invite code active · ends in 1 hour", line(Duration.ofHours(1)))
        assertEquals("Invite code active · ends in under an hour", line(Duration.ofMinutes(59)))
    }

    // Issue 106: the line did not say whom the code is for.
    @Test
    fun `the line says whom the code is for, once the server has said`() {
        fun line(forWhom: String?) = inviteLine(ends, ends.minus(Duration.ofHours(48)), forWhom)
        assertEquals("Invite code for the other parent · ends in 48 hours", line("parent"))
        assertEquals("Invite code for a guest · ends in 48 hours", line("guest"))
        assertEquals("Invite code for a guest (grandmother) · ends in 48 hours", line("grandmother"))
        assertEquals("Invite code active · ends in 48 hours", line(null))
        assertEquals("Invite code active · ends in 48 hours", line("someone new"))
    }

    @Test
    fun `a live invite is asked whom it is for`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        service.forWhom = FamilyAnswer(FamilyResult.DONE, "guest")
        invite.check("fam")
        assertEquals(InviteState(ends, heard = true, forWhom = "guest"), state)
        assertEquals(listOf("inviteStatus fam", "inviteFor fam"), service.calls)
    }

    @Test
    fun `a server that cannot say whom the invite is for still shows it`() {
        service.status = FamilyAnswer(FamilyResult.DONE, "2026-12-22T10:00:00+00:00")
        service.forWhom = FamilyAnswer(FamilyResult.FAILED)
        invite.check("fam")
        assertEquals(InviteState(ends, heard = true), state)
    }

    @Test
    fun `without an invite nobody asks whom it is for`() {
        service.status = FamilyAnswer(FamilyResult.DONE, null)
        invite.check("fam")
        assertEquals(listOf("inviteStatus fam"), service.calls)
    }

    @Test
    fun `an invite that has ended has no line`() {
        assertNull(inviteLine(ends, ends))
        assertNull(inviteLine(ends, ends.plusSeconds(1)))
    }
}
