package com.alezenonos.nestbaby.sync

/** How many changes are still waiting to upload. */
fun interface PendingUploads {
    suspend fun pendingCount(): Int
}

/** Ends the signed-in session. Clearing the phone's copy follows from [SyncLifecycle]. */
fun interface SessionEnder {
    suspend fun endSession()
}

sealed interface SignOutResult {
    data object SignedOut : SignOutResult

    /** Not signed out: [count] changes have not uploaded yet and would be lost, and [photos] leave the phone. */
    data class WouldLose(
        val count: Int,
        val photos: Int = 0,
    ) : SignOutResult
}

/**
 * Signs a parent out, warning first if unsent changes would be lost (sync design, "On the phone") or the phone has
 * [photos], which the server does not keep.
 */
class SignOutGuard(
    private val pending: PendingUploads,
    private val photos: PendingUploads,
    private val session: SessionEnder,
) {
    suspend fun signOut(discardPending: Boolean): SignOutResult {
        val count = pending.pendingCount()
        val leaving = photos.pendingCount()
        if (count + leaving > 0 && !discardPending) return SignOutResult.WouldLose(count, leaving)
        session.endSession()
        return SignOutResult.SignedOut
    }
}

/** What the parent reads before signing out would lose [what]. */
fun lostChangesWarning(what: SignOutResult.WouldLose): String {
    val changes =
        when (what.count) {
            0 -> null
            1 -> "1 change has not uploaded yet and would be lost."
            else -> "${what.count} changes have not uploaded yet and would be lost."
        }
    val (photos, they) = if (what.photos == 1) "1 photo" to "it" else "${what.photos} photos" to "they"
    val leaving =
        "$photos would leave this phone. We don't keep photos on our server, so $they may not come back when you " +
            "sign in again. Save a copy first, on the Family tab. Nappy photos are never in it."
    return listOfNotNull(changes, leaving.takeIf { what.photos > 0 }).joinToString("\n\n")
}
