package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.flow.Flow

/** Who is signed in on this phone, as far as the app knows. */
sealed interface AuthState {
    /** Still loading a saved session. */
    data object Unknown : AuthState

    data object SignedOut : AuthState

    data class SignedIn(
        val userId: String,
    ) : AuthState
}

/** The on-device database's link to the sync service. */
interface SyncEngine {
    /** Starts downloading the family's data and uploading queued changes. */
    suspend fun connect()

    /** Stops syncing and deletes the phone's copy of the data, including unsent changes. */
    suspend fun disconnectAndClear()
}

/**
 * Keeps the sync engine in step with who is signed in: connects for a signed-in parent, and clears
 * the phone's copy when they sign out or another account signs in, so one parent's family data
 * is never shown to another account (sync design, "On the phone").
 */
class SyncLifecycle(
    private val engine: SyncEngine,
) {
    /** Follows [auth] until cancelled. */
    suspend fun follow(auth: Flow<AuthState>) {
        var connectedAs: String? = null
        var cleared = false
        auth.collect { state ->
            when (state) {
                AuthState.Unknown -> Unit

                AuthState.SignedOut -> {
                    if (!cleared) {
                        engine.disconnectAndClear()
                        cleared = true
                    }
                    connectedAs = null
                }

                is AuthState.SignedIn -> {
                    if (connectedAs != state.userId) {
                        if (connectedAs != null) engine.disconnectAndClear()
                        engine.connect()
                        connectedAs = state.userId
                        cleared = false
                    }
                }
            }
        }
    }
}
