package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.logbook.BornEarly
import com.alezenonos.nestbaby.logbook.Easter
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.FestiveChoice
import com.alezenonos.nestbaby.logbook.Sex
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

class FamilyViewTest {
    private val alex = MemberRow("fam", "alex", "owner", "active", "2026-10-16T08:00:00.000000Z", "Alex")
    private val sam = MemberRow("fam", "sam", "parent", "active", "2026-10-17T09:30:00Z", "Sam")
    private val child = ChildRow("child", "fam", "Mia", "2026-10-16")

    @Test
    fun `the view holds the family, the baby and both parents, owner first`() {
        val view = familyView("sam", listOf(sam, alex), listOf(child))
        assertEquals(
            FamilyView(
                userId = "sam",
                familyId = "fam",
                childId = "child",
                childName = "Mia",
                birthDate = LocalDate.of(2026, 10, 16),
                isOwner = false,
                members =
                    listOf(
                        FamilyMember("alex", "Alex", "owner", LocalDate.of(2026, 10, 16)),
                        FamilyMember("sam", "Sam", "parent", LocalDate.of(2026, 10, 17)),
                    ),
            ),
            view,
        )
    }

    @Test
    fun `the parent who created the family is its owner`() {
        assertEquals(true, familyView("alex", listOf(alex, sam), listOf(child))?.isOwner)
        assertEquals(false, familyView("sam", listOf(alex, sam), listOf(child))?.isOwner)
    }

    @Test
    fun `there is no view until the parent's membership and the baby are both on the phone`() {
        assertNull(familyView("alex", emptyList(), listOf(child)))
        assertNull(familyView("alex", listOf(alex), emptyList()))
        assertNull(familyView("someone-else", listOf(alex, sam), listOf(child)))
    }

    @Test
    fun `a removed parent has no view and is not listed`() {
        val removed = sam.copy(status = "removed")
        assertNull(familyView("sam", listOf(alex, removed), listOf(child)))
        val view = familyView("alex", listOf(alex, removed), listOf(child))
        assertEquals(listOf("alex"), view?.members?.map { it.userId })
    }

    @Test
    fun `the view says which festive touches are suggested, all until a parent says`() {
        assertEquals(FestiveChoice(), familyView("alex", listOf(alex), listOf(child))?.festive)
        val picky = child.copy(festiveOff = """["summer"]""", easter = "orthodox")
        assertEquals(
            FestiveChoice(setOf(Festive.SUMMER), Easter.ORTHODOX),
            familyView("alex", listOf(alex), listOf(picky))?.festive,
        )
    }

    @Test
    fun `the view says which growth curves the baby has, none until a parent says`() {
        assertNull(familyView("alex", listOf(alex), listOf(child))?.sex)
        assertEquals(Sex.BOY, familyView("alex", listOf(alex), listOf(child.copy(sex = "boy")))?.sex)
    }

    @Test
    fun `the due date is there once a parent gave one the phone can read`() {
        assertNull(familyView("alex", listOf(alex), listOf(child))?.early)
        assertNull(familyView("alex", listOf(alex), listOf(child.copy(dueDate = "soon")))?.early)
        val view = familyView("alex", listOf(alex), listOf(child.copy(dueDate = "2026-11-20")))
        assertEquals(BornEarly(LocalDate.of(2026, 10, 16), LocalDate.of(2026, 11, 20)), view?.early)
        assertEquals(LocalDate.of(2026, 11, 20), view?.ageFrom(LocalDate.of(2027, 1, 1)))
        val term = familyView("alex", listOf(alex), listOf(child))
        assertEquals(LocalDate.of(2026, 10, 16), term?.ageFrom(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `only the parent's own family and its baby are used`() {
        val other = MemberRow("other", "zoe", "owner", "active", "2026-01-01T00:00:00Z", "Zoe")
        val otherChild = ChildRow("other-child", "other", "Leo", "2026-01-01")
        val view = familyView("alex", listOf(other, alex), listOf(otherChild, child))
        assertEquals("child", view?.childId)
        assertEquals(listOf("alex"), view?.members?.map { it.userId })
    }

    @Test
    fun `a date the phone cannot read leaves the join date empty and the baby without a view`() {
        val odd = alex.copy(joinedAt = "not a time")
        assertNull(familyView("alex", listOf(odd), listOf(child))?.members?.single()?.joinedOn)
        assertNull(familyView("alex", listOf(alex), listOf(child.copy(birthDate = "soon"))))
    }

    @Test
    fun `a parent's line says their role and when they joined`() {
        val owner = FamilyMember("alex", "Alex", "owner", LocalDate.of(2026, 10, 16))
        val parent = FamilyMember("sam", "Sam", "parent", LocalDate.of(2026, 10, 17))
        assertEquals("Owner · joined 16-10-2026", memberLine(owner))
        assertEquals("Parent · joined 17-10-2026", memberLine(parent))
        assertEquals("Parent", memberLine(FamilyMember("sam", "Sam", "parent", null)))
    }

    @Test
    fun `a guest's line says who they are to the baby`() {
        val joined = LocalDate.of(2026, 10, 18)
        assertEquals(
            "Grandmother · joined 18-10-2026",
            memberLine(FamilyMember("maria", "Maria", "guest", joined, "grandmother")),
        )
        assertEquals("Day carer", memberLine(FamilyMember("dan", "Dan", "guest", null, "day_carer")))
        assertEquals("Guest", memberLine(FamilyMember("x", "X", "guest", null, "something new")))
    }

    @Test
    fun `a guest's relationship comes from the phone's copy`() {
        val maria = MemberRow("fam", "maria", "guest", "active", "2026-10-18T09:00:00Z", "Maria", "grandmother")
        val view = familyView("alex", listOf(alex, maria), listOf(child))!!
        assertEquals(listOf(null, "grandmother"), view.members.map { it.relationship })
    }

    @Test
    fun `a family can invite a parent until it has two, and guests do not count`() {
        val maria = MemberRow("fam", "maria", "guest", "active", "2026-10-18T09:00:00Z", "Maria", "grandmother")
        assertEquals(true, familyView("alex", listOf(alex), listOf(child))!!.canInviteParent)
        assertEquals(true, familyView("alex", listOf(alex, maria), listOf(child))!!.canInviteParent)
        assertEquals(false, familyView("alex", listOf(alex, sam), listOf(child))!!.canInviteParent)
        assertEquals(false, familyView("alex", listOf(alex, sam, maria), listOf(child))!!.canInviteParent)
    }

    @Test
    fun `another parent is someone else in the family who is no guest`() {
        val maria = MemberRow("fam", "maria", "guest", "active", "2026-10-18T09:00:00Z", "Maria", "grandmother")
        val view = familyView("alex", listOf(alex, sam, maria), listOf(child))!!
        assertEquals(listOf("sam"), listOf("alex", "sam", "maria", "left").filter(view::isOtherParent))
    }

    @Test
    fun `a guest does not count as another parent`() {
        val maria = MemberRow("fam", "maria", "guest", "active", "2026-10-18T09:00:00Z", "Maria", "grandmother")
        assertEquals(false, familyView("alex", listOf(alex), listOf(child))!!.hasOtherParent)
        assertEquals(false, familyView("alex", listOf(alex, maria), listOf(child))!!.hasOtherParent)
        assertEquals(true, familyView("alex", listOf(alex, sam), listOf(child))!!.hasOtherParent)
        assertEquals(true, familyView("sam", listOf(alex, sam), listOf(child))!!.hasOtherParent)
    }

    @Test
    fun `a family can be deleted only by its owner, alone in it, with nothing logged`() {
        val alone = familyView("alex", listOf(alex, sam.copy(status = "removed")), listOf(child))!!
        assertEquals(true, alone.canDelete(entries = 0, memories = 0, health = 0))
        assertEquals(false, alone.canDelete(entries = 1, memories = 0, health = 0))
        assertEquals(false, alone.canDelete(entries = 0, memories = 1, health = 0))
        assertEquals(false, alone.canDelete(entries = 0, memories = 0, health = 1))
        assertEquals(false, familyView("alex", listOf(alex, sam), listOf(child))!!.canDelete(0, 0, 0))
        assertEquals(false, familyView("sam", listOf(sam), listOf(child))!!.canDelete(0, 0, 0))
    }

    @Test
    fun `a guest's phone has only their own membership, and names nobody else`() {
        val maria = MemberRow("fam", "maria", "guest", "active", "2026-10-18T09:00:00Z", "Maria", "grandmother")
        val view = familyView("maria", listOf(maria), listOf(child))!!
        assertEquals(true, view.isGuest)
        assertEquals(false, view.isOwner)
        assertEquals("Family", view.nameOf("alex"))
        assertEquals("Maria", view.nameOf("maria"))
    }

    @Test
    fun `a parent and an owner are not guests`() {
        val maria = MemberRow("fam", "maria", "guest", "active", "2026-10-18T09:00:00Z", "Maria", "grandmother")
        assertEquals(false, familyView("alex", listOf(alex, sam, maria), listOf(child))!!.isGuest)
        assertEquals(false, familyView("sam", listOf(alex, sam, maria), listOf(child))!!.isGuest)
    }

    @Test
    fun `a name is found by user id, and anyone unknown is Someone`() {
        val view = familyView("alex", listOf(alex, sam), listOf(child))!!
        assertEquals("Sam", view.nameOf("sam"))
        assertEquals("Someone", view.nameOf("gone"))
        assertEquals("sam", view.memberNamed("Sam"))
        assertNull(view.memberNamed("Kim"))
        val twins = view.copy(members = view.members + view.members.map { it.copy(userId = "other-${it.userId}") })
        assertNull(twins.memberNamed("Sam"), "two members share the name, so neither can be told")
    }
}
