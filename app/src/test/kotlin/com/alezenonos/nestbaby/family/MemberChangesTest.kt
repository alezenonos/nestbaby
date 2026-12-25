package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.logbook.Sex
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

// Expected values come from the guest accounts design (docs/superpowers/specs/2026-12-20-guest-accounts-design.md):
// the owner removes a member, a parent or guest leaves, and the removed member's entries stay.
@OptIn(ExperimentalCoroutinesApi::class)
class MemberChangesTest {
    private class FakeService : FamilyService {
        var next = FamilyResult.DONE
        var hold: CompletableDeferred<Unit>? = null
        val calls = mutableListOf<String>()

        private suspend fun answer(call: String): FamilyResult {
            calls += call
            val mine = next
            hold?.await()
            return mine
        }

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

        override suspend fun inviteStatus(familyId: String) = error("not used")

        override suspend fun inviteFor(familyId: String) = error("not used")

        override suspend fun cancelInvite(familyId: String) = error("not used")

        override suspend fun removeMember(userId: String) = answer("remove $userId")

        override suspend fun leaveFamily() = answer("leave")

        override suspend fun deleteFamily() = answer("delete family")

        override suspend fun setDisplayName(name: String) = answer("name $name")
    }

    private val service = FakeService()
    private var waiting = 0
    private val changes = MemberChanges(service, { waiting }, CoroutineScope(UnconfinedTestDispatcher()))
    private val state get() = changes.state.value

    @Test
    fun `nothing is said before anything is asked`() {
        assertEquals(MemberChangeState(), state)
    }

    @Test
    fun `removing a member asks the server and says nothing when it worked`() {
        changes.remove("maria")
        assertEquals(listOf("remove maria"), service.calls)
        assertEquals(MemberChangeState(), state)
    }

    @Test
    fun `leaving asks the server and says nothing when it worked`() {
        changes.leave()
        assertEquals(listOf("leave"), service.calls)
        assertEquals(MemberChangeState(), state)
    }

    // "What you logged stays with the family": a leave before the phone's own entries upload would
    // have the server refuse them afterwards, so the leave waits.
    @Test
    fun `leaving with one entry still to upload does not ask the server and says to wait`() {
        waiting = 1
        changes.leave()
        assertEquals(emptyList<String>(), service.calls)
        assertEquals(MemberChangeState("1 change has not uploaded yet. Leave once it has."), state)
    }

    @Test
    fun `leaving with several entries still to upload says how many`() {
        waiting = 3
        changes.leave()
        assertEquals(emptyList<String>(), service.calls)
        assertEquals(MemberChangeState("3 changes have not uploaded yet. Leave once they have."), state)
    }

    @Test
    fun `leaving works once the entries have uploaded`() {
        waiting = 2
        changes.leave()
        waiting = 0
        changes.leave()
        assertEquals(listOf("leave"), service.calls)
        assertEquals(MemberChangeState(), state)
    }

    @Test
    fun `deleting the family asks the server and says nothing when it worked`() {
        changes.deleteFamily()
        assertEquals(listOf("delete family"), service.calls)
        assertEquals(MemberChangeState(), state)
    }

    // An entry or a delete the server has not heard of yet would make it judge "empty" on old news.
    @Test
    fun `deleting the family with changes still to upload does not ask the server and says to wait`() {
        waiting = 1
        changes.deleteFamily()
        assertEquals(MemberChangeState("1 change has not uploaded yet. Delete the family once it has."), state)
        waiting = 2
        changes.deleteFamily()
        assertEquals(MemberChangeState("2 changes have not uploaded yet. Delete the family once they have."), state)
        assertEquals(emptyList<String>(), service.calls)
    }

    @Test
    fun `a family the server finds is not empty is said so`() {
        service.next = FamilyResult.NOT_EMPTY
        changes.deleteFamily()
        val message = "Something is logged in this family or someone else is in it, so it was not deleted."
        assertEquals(MemberChangeState(message), state)
    }

    @Test
    fun `the owner removes a member whatever waits on the owner's phone`() {
        waiting = 2
        changes.remove("maria")
        assertEquals(listOf("remove maria"), service.calls)
    }

    @Test
    fun `a remove that fails offline says a connection is needed`() {
        service.next = FamilyResult.OFFLINE
        changes.remove("maria")
        assertEquals(MemberChangeState("You need a connection for this. Check it and try again."), state)
    }

    @Test
    fun `a leave the server refuses says to try again`() {
        service.next = FamilyResult.FAILED
        changes.leave()
        assertEquals(MemberChangeState("Something went wrong. Please try again."), state)
    }

    @Test
    fun `the screen is busy while the server is asked, and a second tap waits`() {
        service.hold = CompletableDeferred()
        changes.remove("maria")
        assertEquals(MemberChangeState(busy = true), state)
        changes.leave()
        assertEquals(listOf("remove maria"), service.calls)
        service.hold?.complete(Unit)
        assertEquals(MemberChangeState(), state)
    }

    @Test
    fun `a new try clears the last message`() {
        service.next = FamilyResult.OFFLINE
        changes.leave()
        service.next = FamilyResult.DONE
        changes.leave()
        assertEquals(MemberChangeState(), state)
    }

    @Test
    fun `forgetting clears the message for the next person on this phone`() {
        service.next = FamilyResult.OFFLINE
        changes.leave()
        changes.forget()
        assertEquals(MemberChangeState(), state)
    }

    @Test
    fun `changing your name asks the server`() {
        changes.name.edit()
        changes.name.save("Mum")
        assertEquals(listOf("name Mum"), service.calls)
    }

    @Test
    fun `forgetting closes a name being edited for the next person on this phone`() {
        changes.name.edit()
        changes.forget()
        assertEquals(NameChangeState(), changes.name.state.value)
    }

    @Test
    fun `an answer that arrives after forgetting is dropped`() {
        service.next = FamilyResult.OFFLINE
        service.hold = CompletableDeferred()
        changes.leave()
        changes.forget()
        service.hold?.complete(Unit)
        assertEquals(MemberChangeState(), state)
    }

    @Test
    fun `the questions say what removing, leaving and deleting do`() {
        assertEquals(
            "Remove Maria from the family? They stop seeing Mia's log. What they logged stays.",
            removeQuestion("Maria", "Mia"),
        )
        assertEquals(
            "Leave this family? Mia's log goes from this phone. What you logged stays with the family. " +
                "To come back you need a new invite.",
            leaveQuestion("Mia"),
        )
        assertEquals(
            "Delete this family? Mia's profile goes for good; nothing is logged in it yet. " +
                "You can then join the other parent with their invite code, or start again.",
            deleteFamilyQuestion("Mia"),
        )
    }
}
