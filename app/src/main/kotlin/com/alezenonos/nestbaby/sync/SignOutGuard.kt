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

    /** Not signed out: [count] changes have not uploaded yet and would be lost. */
    data class WouldLose(
        val count: Int,
    ) : SignOutResult
}

/** Signs a parent out, warning first if unsent changes would be lost (sync design, "On the phone"). */
class SignOutGuard(
    private val pending: PendingUploads,
    private val session: SessionEnder,
) {
    suspend fun signOut(discardPending: Boolean): SignOutResult {
        val count = pending.pendingCount()
        if (count > 0 && !discardPending) return SignOutResult.WouldLose(count)
        session.endSession()
        return SignOutResult.SignedOut
    }
}

/** What the parent reads before signing out with [count] changes still waiting to upload. */
fun lostChangesWarning(count: Int): String =
    if (count == 1) {
        "1 change has not uploaded yet and would be lost."
    } else {
        "$count changes have not uploaded yet and would be lost."
    }
