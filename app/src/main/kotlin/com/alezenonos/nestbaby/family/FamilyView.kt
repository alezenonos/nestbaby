package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.logbook.BornEarly
import com.alezenonos.nestbaby.logbook.FestiveChoice
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.SOMEONE
import com.alezenonos.nestbaby.logbook.Sex
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.festiveChoice
import java.time.LocalDate
import java.time.format.DateTimeParseException

private const val ACTIVE = "active"
private const val OWNER = "owner"
private const val GUEST = "guest"
private const val MAX_PARENTS = 2
private const val DATE_LENGTH = 10

/** A family membership as the phone's copy holds it, every value as text. */
data class MemberRow(
    val familyId: String,
    val userId: String,
    val role: String,
    val status: String,
    val joinedAt: String,
    val displayName: String,
    val relationship: String? = null,
)

/** A baby's profile as the phone's copy holds it, every value as text; [sex] once a parent gave it. */
data class ChildRow(
    val id: String,
    val familyId: String,
    val name: String,
    val birthDate: String,
    val sex: String? = null,
    val festiveOff: String? = null,
    val easter: String? = null,
    val dueDate: String? = null,
)

/**
 * A parent or guest in the family. [joinedOn] is null when the phone could not read the date;
 * [relationship] is who a guest is to the baby, as the server stores it.
 */
data class FamilyMember(
    val userId: String,
    val displayName: String,
    val role: String,
    val joinedOn: LocalDate?,
    val relationship: String? = null,
) {
    val isGuest get() = role == GUEST
}

/**
 * The signed-in parent's family: who they are in it, the baby, and the parents (owner first). It is
 * also where their entries go: logged by them, into this family and its baby. [sex] picks the growth curves;
 * null until a parent says. [festive] is what the memory form suggests, and [early] is there once a parent gave
 * the due date of a baby born early.
 */
data class FamilyView(
    val userId: String,
    override val familyId: String,
    override val childId: String,
    val childName: String,
    val birthDate: LocalDate,
    val isOwner: Boolean,
    val members: List<FamilyMember>,
    val sex: Sex? = null,
    val festive: FestiveChoice = FestiveChoice(),
    val early: BornEarly? = null,
) : LogContext {
    override val authorId get() = userId

    /** Whether the signed-in member is a guest: they log and see the log, and nothing else. */
    val isGuest get() = members.any { it.userId == userId && it.isGuest }

    /** Whether another parent can still be invited: a family has at most two, the owner included. */
    val canInviteParent get() = members.count { !it.isGuest } < MAX_PARENTS

    /** The date the baby's age counts from on [day], for what follows guidance by age: later for one born early. */
    fun ageFrom(day: LocalDate): LocalDate = early?.ageFrom(day) ?: birthDate

    /** The user ids of the family's parents, the owner first. */
    val parentIds get() = members.filterNot { it.isGuest }.map { it.userId }

    /** The user id of the other parent; null for a parent alone. */
    val otherParent get() = parentIds.firstOrNull { it != userId }

    override val hasOtherParent get() = otherParent != null

    override fun isOtherParent(userId: String): Boolean {
        val member = members.firstOrNull { it.userId == userId }
        return member?.isGuest == false && userId != this.userId
    }

    /**
     * Whether the signed-in member can delete the family: its owner, alone in it, with none of its
     * [entries] or [memories] on the phone. The server checks again.
     */
    fun canDelete(
        entries: Int,
        memories: Int,
        health: Int,
    ) = isOwner && members.size == 1 && entries == 0 && memories == 0 && health == 0

    /**
     * The display name of the member with [userId]; "Someone" for one no longer in the family. A
     * guest's phone holds no name but their own, so everyone else reads "Family".
     */
    override fun nameOf(userId: String): String =
        members.firstOrNull { it.userId == userId }?.displayName ?: if (isGuest) "Family" else SOMEONE

    override fun memberNamed(name: String): String? = members.singleOrNull { it.displayName == name }?.userId
}

/**
 * Builds the view for [userId] from the phone's copy; null until their active membership and the
 * family's baby are both there.
 */
fun familyView(
    userId: String,
    members: List<MemberRow>,
    children: List<ChildRow>,
): FamilyView? {
    val active = members.filter { it.status == ACTIVE }
    val mine = active.firstOrNull { it.userId == userId }
    val child = children.firstOrNull { it.familyId == mine?.familyId }
    val born = child?.let { dateOf(it.birthDate) }
    if (mine == null || child == null || born == null) return null
    return FamilyView(
        userId = userId,
        familyId = mine.familyId,
        childId = child.id,
        childName = child.name,
        birthDate = born,
        isOwner = mine.role == OWNER,
        members =
            active
                .filter { it.familyId == mine.familyId }
                .sortedWith(compareBy({ it.role != OWNER }, { it.joinedAt }))
                .map { FamilyMember(it.userId, it.displayName, it.role, dateOf(it.joinedAt), it.relationship) },
        sex = Sex.of(child.sex),
        festive = festiveChoice(child.festiveOff, child.easter),
        early = child.dueDate?.let(::dateOf)?.let { BornEarly(born, it) },
    )
}

/** The date at the start of a date or timestamp as the phone's copy holds it ("2026-10-16…"). */
private fun dateOf(text: String): LocalDate? =
    try {
        LocalDate.parse(text.take(DATE_LENGTH))
    } catch (_: DateTimeParseException) {
        null
    }

/** The line under a member's name: "Owner · joined 2026-10-16", or who a guest is to the baby. */
fun memberLine(member: FamilyMember): String {
    val role =
        when (member.role) {
            OWNER -> "Owner"
            GUEST -> relationshipLabel(member.relationship) ?: "Guest"
            else -> "Parent"
        }
    return member.joinedOn?.let { "$role · joined ${dateText(it)}" } ?: role
}
