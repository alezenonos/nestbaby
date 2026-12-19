package com.alezenonos.nestbaby.account

import com.alezenonos.nestbaby.sync.AuthState

/** What the app shows first. */
enum class Landing {
    /** Nothing yet: the saved session or the first sync is still loading. */
    LOADING,

    /** The welcome, sign-up and sign-in screens. */
    WELCOME,

    /** Signed in without a family: create the baby's profile or join with an invite code. */
    CHOICE,

    TODAY,
}

/**
 * Picks the first screen. [inFamily] is whether the signed-in parent belongs to a family, or null
 * until the first sync has answered.
 */
fun landing(
    auth: AuthState,
    inFamily: Boolean?,
): Landing =
    when (auth) {
        AuthState.Unknown -> Landing.LOADING
        AuthState.SignedOut -> Landing.WELCOME
        is AuthState.SignedIn ->
            when (inFamily) {
                null -> Landing.LOADING
                true -> Landing.TODAY
                false -> Landing.CHOICE
            }
    }

/**
 * Whether the signed-in parent belongs to a family, from the phone's copy: yes as soon as their
 * membership is there, no once a completed sync shows none, and null (not known yet) before that.
 */
fun familyAnswer(
    hasMembership: Boolean,
    synced: Boolean,
): Boolean? =
    when {
        hasMembership -> true
        synced -> false
        else -> null
    }

/**
 * The sign-in state to show after [next] arrives: a signed-in parent stays signed in while the
 * session cannot be checked (a refresh that fails offline), so the app keeps working offline.
 */
fun lastKnown(
    previous: AuthState,
    next: AuthState,
): AuthState = if (next == AuthState.Unknown && previous is AuthState.SignedIn) previous else next
