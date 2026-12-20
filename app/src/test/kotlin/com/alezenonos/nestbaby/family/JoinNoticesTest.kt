package com.alezenonos.nestbaby.family

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

class JoinNoticesTest {
    private class FakeStore : SeenMembers {
        val saved = mutableMapOf<String, Set<String>>()

        override fun seen(
            userId: String,
            familyId: String,
        ) = saved["$userId $familyId"]

        override fun remember(
            userId: String,
            familyId: String,
            members: Set<String>,
        ) {
            saved["$userId $familyId"] = members
        }

        override fun clear() = saved.clear()
    }

    private val alex = FamilyMember("alex", "Alex", "owner", LocalDate.of(2026, 10, 16))
    private val sam = FamilyMember("sam", "Sam", "parent", LocalDate.of(2026, 10, 17))

    private fun view(vararg members: FamilyMember) =
        FamilyView("alex", "fam", "child", "Mia", LocalDate.of(2026, 10, 16), isOwner = true, members.toList())

    private val store = FakeStore()
    private val notices = JoinNotices(store)

    @Test
    fun `the first time a phone sees the family nobody is announced, and who is there is remembered`() {
        assertEquals(emptyList<FamilyMember>(), notices.joined(view(alex, sam)))
        assertEquals(setOf("alex", "sam"), store.seen("alex", "fam"))
    }

    @Test
    fun `a parent who joins later is announced by name`() {
        notices.joined(view(alex))
        assertEquals(listOf(sam), notices.joined(view(alex, sam)))
    }

    @Test
    fun `the announcement repeats until it is acknowledged, then stops`() {
        notices.joined(view(alex))
        notices.joined(view(alex, sam))
        assertEquals(listOf(sam), notices.joined(view(alex, sam)))
        notices.acknowledge(view(alex, sam))
        assertEquals(emptyList<FamilyMember>(), notices.joined(view(alex, sam)))
    }

    @Test
    fun `each account on the phone has its own memory`() {
        notices.joined(view(alex))
        val asSam = view(alex, sam).copy(userId = "sam", isOwner = false)
        assertEquals(emptyList<FamilyMember>(), notices.joined(asSam))
    }

    @Test
    fun `signing out forgets who was seen`() {
        notices.joined(view(alex))
        notices.forget()
        assertNull(store.seen("alex", "fam"))
    }

    @Test
    fun `the notice names who joined and whose log they can see`() {
        val kim = FamilyMember("kim", "Kim", "parent", null)
        assertEquals(
            JoinNotice("Sam joined your family", "They can now see and add to Mia's log."),
            joinNotice(listOf(sam), "Mia"),
        )
        assertEquals(
            JoinNotice("Sam and Kim joined your family", "They can now see and add to Mia's log."),
            joinNotice(listOf(sam, kim), "Mia"),
        )
        assertNull(joinNotice(emptyList(), "Mia"))
    }

    @Test
    fun `the notice for a guest says who they are and what a guest gets`() {
        val maria = FamilyMember("maria", "Maria", "guest", null, "grandmother")
        val dan = FamilyMember("dan", "Dan", "guest", null, "day_carer")
        val guestText = "They can see and add to Mia's log, but not memories or other people's names."
        assertEquals(
            JoinNotice("Maria (grandmother) joined as a guest", guestText),
            joinNotice(listOf(maria), "Mia"),
        )
        assertEquals(
            JoinNotice("Maria (grandmother) and Dan (day carer) joined as guests", guestText),
            joinNotice(listOf(maria, dan), "Mia"),
        )
        assertEquals(
            JoinNotice("Sam and Maria (grandmother) joined your family", "They can now see and add to Mia's log."),
            joinNotice(listOf(sam, maria), "Mia"),
        )
    }
}
