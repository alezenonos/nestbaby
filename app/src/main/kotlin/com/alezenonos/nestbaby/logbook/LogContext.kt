package com.alezenonos.nestbaby.logbook

/** How the signed-in parent's own entries name them. */
const val YOU = "You"

/** Who logged what an import brought in, unless this app's own copy named a member of the family. */
const val ANOTHER_APP = "Another app"

/** The name for someone who is no longer in the family. */
const val SOMEONE = "Someone"

/** Who is logging and where entries go: the signed-in parent, their family and its child. */
interface LogContext {
    /** The signed-in parent's user id. */
    val authorId: String
    val familyId: String
    val childId: String

    /** Whether the family has another active parent, whose phone gets the memories' photos too. */
    val hasOtherParent: Boolean get() = false

    /** Whether [userId] is the family's other active parent; not for one who left, or a guest. */
    fun isOtherParent(userId: String): Boolean = false

    /** A family member's display name; an id the family does not know gives [SOMEONE]. */
    fun nameOf(userId: String): String

    /** The user id of the one family member called [name]; null when nobody is, or more than one. */
    fun memberNamed(name: String): String? = null
}

/** Whether [other] is the same parent in the same family, with the same baby. */
internal fun LogContext.sameAs(other: LogContext?): Boolean =
    other != null && authorId == other.authorId && familyId == other.familyId && childId == other.childId
