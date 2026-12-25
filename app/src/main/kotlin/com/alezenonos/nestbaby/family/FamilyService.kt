package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.logbook.Sex
import java.time.LocalDate

/** How the server answered a family request. */
enum class FamilyResult {
    DONE,

    /** The invite code is wrong, used, withdrawn or expired; the server does not say which. */
    BAD_CODE,

    /** Too many wrong invite codes from this account in the last hour. */
    TOO_MANY,
    ALREADY_IN_FAMILY,

    /** Only the family's owner can create an invite code. */
    NOT_OWNER,

    /** The family has two parents already, so only a guest can be invited. */
    TWO_PARENTS,

    /** The code is a guest's and does not say who they are: ask, then send the code again. */
    NEEDS_RELATIONSHIP,

    /** The family has something logged or another member, so it cannot be deleted. */
    NOT_EMPTY,
    OFFLINE,
    FAILED,
}

/** A result and what came with it: the new family's id, or the new invite code. */
data class FamilyAnswer(
    val result: FamilyResult,
    val value: String? = null,
)

/** The result for the server's answer to an invite code: [refusal] is null when it was accepted. */
fun resultForJoinRefusal(refusal: String?): FamilyResult =
    when (refusal) {
        null -> FamilyResult.DONE
        "invitation is not valid" -> FamilyResult.BAD_CODE
        "too many attempts" -> FamilyResult.TOO_MANY
        "relationship needed" -> FamilyResult.NEEDS_RELATIONSHIP
        else -> FamilyResult.FAILED
    }

/** The result for an error the server raised with [message]. */
fun resultForError(message: String?): FamilyResult =
    when (message) {
        "already in a family" -> FamilyResult.ALREADY_IN_FAMILY
        "only the family owner can invite" -> FamilyResult.NOT_OWNER
        "the family already has two parents" -> FamilyResult.TWO_PARENTS
        "the family is not empty" -> FamilyResult.NOT_EMPTY
        else -> FamilyResult.FAILED
    }

/** Creating a family, inviting the other parent and joining, on the server. All need a connection. */
interface FamilyService {
    /**
     * Creates the family with its baby and makes the caller its owner; answers the family's id. [sex] is
     * null when the parent did not say.
     */
    suspend fun createFamily(
        childName: String,
        birthDate: LocalDate,
        sex: Sex?,
    ): FamilyAnswer

    /**
     * Creates an invite code for [familyId], withdrawing any earlier one; answers the code. The code
     * makes a parent, or a guest when [guest] is set. A family with two parents gets only guest codes.
     * A guest code can carry who the guest is ([relationship], a [Relationship.key]); the guest is
     * then not asked.
     */
    suspend fun createInvitation(
        familyId: String,
        guest: Boolean = false,
        relationship: String? = null,
    ): FamilyAnswer

    /**
     * Joins the family of [code]. A guest whose code does not say who they are sends it as
     * [relationship] (a [Relationship.key]); without one the answer is
     * [FamilyResult.NEEDS_RELATIONSHIP] and the code stays unused.
     */
    suspend fun join(
        code: String,
        relationship: String? = null,
    ): FamilyResult

    /**
     * When [familyId]'s live invite ends, as the server writes the time, or no value when there is
     * none. Owner only.
     */
    suspend fun inviteStatus(familyId: String): FamilyAnswer

    /**
     * Whom [familyId]'s live invite is for: "parent", "guest", or the [Relationship.key] its guest code
     * carries; no value when there is none. Owner only.
     */
    suspend fun inviteFor(familyId: String): FamilyAnswer

    /** Withdraws [familyId]'s unused invite. Owner only. */
    suspend fun cancelInvite(familyId: String): FamilyResult

    /** Removes the member with [userId] from the caller's family; what they logged stays. Owner only. */
    suspend fun removeMember(userId: String): FamilyResult

    /** Takes the caller out of their family; what they logged stays. Not for the owner. */
    suspend fun leaveFamily(): FamilyResult

    /**
     * Deletes the caller's family and its baby's profile. Owner only, and only while they are alone in
     * it with nothing logged: the way out of a family made by mistake, which an owner cannot leave.
     */
    suspend fun deleteFamily(): FamilyResult

    /** Changes the caller's own display name in their family to [name], 1 to 50 characters. */
    suspend fun setDisplayName(name: String): FamilyResult
}
