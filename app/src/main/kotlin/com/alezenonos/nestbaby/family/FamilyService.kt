package com.alezenonos.nestbaby.family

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
        else -> FamilyResult.FAILED
    }

/** The result for an error the server raised with [message]. */
fun resultForError(message: String?): FamilyResult =
    when (message) {
        "already in a family" -> FamilyResult.ALREADY_IN_FAMILY
        "only the family owner can invite" -> FamilyResult.NOT_OWNER
        "the family already has two parents" -> FamilyResult.TWO_PARENTS
        else -> FamilyResult.FAILED
    }

/** Creating a family, inviting the other parent and joining, on the server. All need a connection. */
interface FamilyService {
    /** Creates the family with its baby and makes the caller its owner; answers the family's id. */
    suspend fun createFamily(
        childName: String,
        birthDate: LocalDate,
    ): FamilyAnswer

    /**
     * Creates an invite code for [familyId], withdrawing any earlier one; answers the code. The code
     * makes a parent, or a guest when [guest] is set. A family with two parents gets only guest codes.
     */
    suspend fun createInvitation(
        familyId: String,
        guest: Boolean = false,
    ): FamilyAnswer

    suspend fun join(code: String): FamilyResult

    /**
     * When [familyId]'s live invite ends, as the server writes the time, or no value when there is
     * none. Owner only.
     */
    suspend fun inviteStatus(familyId: String): FamilyAnswer

    /** Withdraws [familyId]'s unused invite. Owner only. */
    suspend fun cancelInvite(familyId: String): FamilyResult
}
