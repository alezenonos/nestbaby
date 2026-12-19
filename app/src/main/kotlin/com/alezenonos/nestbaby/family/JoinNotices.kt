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
     * The names of parents in [view] this phone has not seen before. The first time it sees the
     * family it announces nobody and remembers who is there.
     */
    fun joined(view: FamilyView): List<String> {
        val seen =
            store.seen(view.userId, view.familyId) ?: view.members
                .map { it.userId }
                .toSet()
                .also { acknowledge(view) }
        return view.members.filter { it.userId !in seen }.map { it.displayName }
    }

    /** The parent has read the notice: everyone in [view] counts as seen. */
    fun acknowledge(view: FamilyView) {
        store.remember(view.userId, view.familyId, view.members.map { it.userId }.toSet())
    }

    fun forget() = store.clear()
}

/** The notice for [names] joining the family of [childName]; null when nobody did. */
fun joinNotice(
    names: List<String>,
    childName: String,
): JoinNotice? {
    if (names.isEmpty()) return null
    val who = if (names.size == 1) names.single() else names.dropLast(1).joinToString(", ") + " and " + names.last()
    return JoinNotice("$who joined your family", "They can now see and add to $childName's log.")
}
