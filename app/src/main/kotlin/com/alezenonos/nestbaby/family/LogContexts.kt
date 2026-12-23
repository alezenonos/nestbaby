package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.account.lastKnown
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.sync.AuthState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold

/**
 * Where entries go as sign-in changes: the family of the signed-in parent ([familyOf] their user id),
 * or null while nobody is signed in or their family is not on the phone yet. A signed-in parent whose
 * session cannot be checked offline keeps their log.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun logContexts(
    auth: Flow<AuthState>,
    familyOf: (String) -> Flow<FamilyView?>,
): Flow<LogContext?> =
    auth
        .runningFold<AuthState, AuthState>(AuthState.Unknown, ::lastKnown)
        .drop(1)
        .flatMapLatest { state ->
            if (state is AuthState.SignedIn) familyOf(state.userId) else flowOf(null)
        }.distinctUntilChanged()

/** Only a parent's family; null for a guest, who gets no memories and no photos. */
fun Flow<LogContext?>.forParents(): Flow<LogContext?> =
    map { context -> (context as? FamilyView)?.takeUnless { it.isGuest } }.distinctUntilChanged()
