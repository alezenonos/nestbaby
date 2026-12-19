package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SignOutGuardTest {
    private class Fakes(
        private val pending: Int,
    ) : PendingUploads,
        SessionEnder {
        var signedOut = false

        override suspend fun pendingCount(): Int = pending

        override suspend fun endSession() {
            signedOut = true
        }
    }

    @Test
    fun `signs out at once when nothing is waiting to upload`() =
        runTest {
            val fakes = Fakes(pending = 0)
            assertEquals(SignOutResult.SignedOut, SignOutGuard(fakes, fakes).signOut(discardPending = false))
            assertTrue(fakes.signedOut)
        }

    @Test
    fun `warns instead of signing out when changes would be lost`() =
        runTest {
            val fakes = Fakes(pending = 3)
            assertEquals(SignOutResult.WouldLose(3), SignOutGuard(fakes, fakes).signOut(discardPending = false))
            assertFalse(fakes.signedOut)
        }

    @Test
    fun `signs out anyway once the parent accepts the loss`() =
        runTest {
            val fakes = Fakes(pending = 3)
            assertEquals(SignOutResult.SignedOut, SignOutGuard(fakes, fakes).signOut(discardPending = true))
            assertTrue(fakes.signedOut)
        }

    @Test
    fun `the warning says how many changes would be lost`() {
        assertEquals("1 change has not uploaded yet and would be lost.", lostChangesWarning(1))
        assertEquals("3 changes have not uploaded yet and would be lost.", lostChangesWarning(3))
    }
}
