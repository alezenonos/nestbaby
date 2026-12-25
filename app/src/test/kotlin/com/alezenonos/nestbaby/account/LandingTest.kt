package com.alezenonos.nestbaby.account

import com.alezenonos.nestbaby.sync.AuthState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LandingTest {
    private val signedIn = AuthState.SignedIn("user-1")

    @Test
    fun `waits while the saved session is still loading`() {
        assertEquals(Landing.LOADING, landing(AuthState.Unknown, inFamily = null))
        assertEquals(Landing.LOADING, landing(AuthState.Unknown, inFamily = true))
    }

    @Test
    fun `a signed-out parent sees the welcome screens`() {
        assertEquals(Landing.WELCOME, landing(AuthState.SignedOut, inFamily = null))
        assertEquals(Landing.WELCOME, landing(AuthState.SignedOut, inFamily = true))
    }

    @Test
    fun `a signed-in parent waits until the first sync says whether they have a family`() {
        assertEquals(Landing.LOADING, landing(signedIn, inFamily = null))
    }

    @Test
    fun `a signed-in parent with no family chooses to create or join one`() {
        assertEquals(Landing.CHOICE, landing(signedIn, inFamily = false))
    }

    @Test
    fun `a signed-in parent in a family lands on Today`() {
        assertEquals(Landing.TODAY, landing(signedIn, inFamily = true))
    }

    @Test
    fun `the tabs wait until the family and its baby are on the phone, so nothing is logged into nowhere`() {
        assertEquals(Landing.LOADING, landing(signedIn, inFamily = true, familyReady = false))
        assertEquals(Landing.TODAY, landing(signedIn, inFamily = true, familyReady = true))
        assertEquals(Landing.CHOICE, landing(signedIn, inFamily = false, familyReady = false))
    }

    @Test
    fun `an account that has not agreed yet finishes before anything else`() {
        assertEquals(Landing.FINISH, landing(signedIn, inFamily = null, finished = false))
        assertEquals(Landing.FINISH, landing(signedIn, inFamily = false, finished = false))
        assertEquals(Landing.FINISH, landing(signedIn, inFamily = true, finished = false))
        assertEquals(Landing.WELCOME, landing(AuthState.SignedOut, inFamily = null, finished = false))
        assertEquals(Landing.LOADING, landing(AuthState.Unknown, inFamily = null, finished = false))
    }

    @Test
    fun `family membership is unknown until the phone has it or a sync has finished without it`() {
        assertEquals(true, familyAnswer(hasMembership = true, synced = false))
        assertEquals(true, familyAnswer(hasMembership = true, synced = true))
        assertEquals(false, familyAnswer(hasMembership = false, synced = true))
        assertEquals(null, familyAnswer(hasMembership = false, synced = false))
    }

    @Test
    fun `a signed-in parent stays signed in while the session cannot be checked`() {
        assertEquals(signedIn, lastKnown(previous = signedIn, next = AuthState.Unknown))
    }

    @Test
    fun `every other change of sign-in state is taken as it comes`() {
        assertEquals(AuthState.Unknown, lastKnown(previous = AuthState.SignedOut, next = AuthState.Unknown))
        assertEquals(AuthState.Unknown, lastKnown(previous = AuthState.Unknown, next = AuthState.Unknown))
        assertEquals(AuthState.SignedOut, lastKnown(previous = signedIn, next = AuthState.SignedOut))
        assertEquals(signedIn, lastKnown(previous = AuthState.Unknown, next = signedIn))
        val other = AuthState.SignedIn("someone-else")
        assertEquals(other, lastKnown(previous = signedIn, next = other))
    }
}
