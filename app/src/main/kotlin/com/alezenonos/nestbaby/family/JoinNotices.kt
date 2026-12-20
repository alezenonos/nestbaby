package com.alezenonos.nestbaby.family

/** The parents this phone has already seen in a family, remembered between runs of the app. */
interface SeenMembers {
    /** The user ids [userId] has seen in [familyId]; null when nothing is remembered. */
    fun seen(
        userId: String,
        familyId: String,
    ): Set<String>?

    fun remember(
        userId: String,
        familyId: String,
        members: Set<String>,
    )

    /** Forgets everything, as when the parent signs out. */
    fun clear()
}

/** What the owner reads when someone has joined. */
data class JoinNotice(
    val title: String,
    val text: String,
)

/**
 * Tells a parent when someone new is in their family, so an invite that reached the wrong person is
 * noticed. The phone works it out from the family it syncs; nothing is sent by the server.
 */
class JoinNotices(
    private val store: SeenMembers,
) {
    /**
     * The members of [view] this phone has not seen before. The first time it sees the family it
     * announces nobody and remembers who is there.
     */
    fun joined(view: FamilyView): List<FamilyMember> {
        val seen =
            store.seen(view.userId, view.familyId) ?: view.members
                .map { it.userId }
                .toSet()
                .also { acknowledge(view) }
        return view.members.filter { it.userId !in seen }
    }

    /** The parent has read the notice: everyone in [view] counts as seen. */
    fun acknowledge(view: FamilyView) {
        store.remember(view.userId, view.familyId, view.members.map { it.userId }.toSet())
    }

    fun forget() = store.clear()
}

/**
 * The notice for [members] joining the family of [childName]; null when nobody did. A guest is
 * named with who they are to the baby, and when only guests joined it says what a guest gets.
 */
fun joinNotice(
    members: List<FamilyMember>,
    childName: String,
): JoinNotice? {
    if (members.isEmpty()) return null
    val names = members.map(::noticeName)
    val who = if (names.size == 1) names.single() else names.dropLast(1).joinToString(", ") + " and " + names.last()
    val guests = if (members.size == 1) "a guest" else "guests"
    return if (members.any { !it.isGuest }) {
        JoinNotice("$who joined your family", "They can now see and add to $childName's log.")
    } else {
        JoinNotice(
            "$who joined as $guests",
            "They can see and add to $childName's log, but not memories or other people's names.",
        )
    }
}

/** "Maria (grandmother)" for a guest whose relationship is known; the display name otherwise. */
private fun noticeName(member: FamilyMember): String {
    val relationship = relationshipLabel(member.relationship)?.takeIf { member.isGuest }
    return relationship?.let { "${member.displayName} (${it.lowercase()})" } ?: member.displayName
}
