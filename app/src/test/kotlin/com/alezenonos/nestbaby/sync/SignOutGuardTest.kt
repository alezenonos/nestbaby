package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SignOutGuardTest {
    private class Fakes(
        private val pending: Int = 0,
    ) : PendingUploads,
        SessionEnder {
        var signedOut = false

        override suspend fun pendingCount(): Int = pending

        override suspend fun endSession() {
            signedOut = true
        }
    }

    private val noPhotos = PendingUploads { 0 }

    @Test
    fun `signs out at once when nothing is waiting to upload`() =
        runTest {
            val fakes = Fakes(pending = 0)
            assertEquals(SignOutResult.SignedOut, SignOutGuard(fakes, noPhotos, fakes).signOut(discardPending = false))
            assertTrue(fakes.signedOut)
        }

    @Test
    fun `warns instead of signing out when changes would be lost`() =
        runTest {
            val fakes = Fakes(pending = 3)
            val guard = SignOutGuard(fakes, noPhotos, fakes)
            assertEquals(SignOutResult.WouldLose(3), guard.signOut(discardPending = false))
            assertFalse(fakes.signedOut)
        }

    @Test
    fun `warns when photos would leave the phone, as the server does not keep them`() =
        runTest {
            val fakes = Fakes()
            val guard = SignOutGuard(fakes, { 2 }, fakes)
            assertEquals(SignOutResult.WouldLose(0, photos = 2), guard.signOut(discardPending = false))
            assertFalse(fakes.signedOut)
            assertEquals(SignOutResult.SignedOut, guard.signOut(discardPending = true))
        }

    @Test
    fun `signs out anyway once the parent accepts the loss`() =
        runTest {
            val fakes = Fakes(pending = 3)
            assertEquals(SignOutResult.SignedOut, SignOutGuard(fakes, noPhotos, fakes).signOut(discardPending = true))
            assertTrue(fakes.signedOut)
        }

    @Test
    fun `the warning says what would be lost`() {
        val changes = "3 changes have not uploaded yet and would be lost."
        val photos =
            "12 photos would leave this phone. We don't keep photos on our server, so they may not come back when " +
                "you sign in again. Save a copy first, on the Family tab. Nappy photos are never in it."
        val change = "1 change has not uploaded yet and would be lost."
        assertEquals(change, lostChangesWarning(SignOutResult.WouldLose(1)))
        assertEquals(changes, lostChangesWarning(SignOutResult.WouldLose(3)))
        assertEquals(photos, lostChangesWarning(SignOutResult.WouldLose(0, 12)))
        assertEquals("$changes\n\n$photos", lostChangesWarning(SignOutResult.WouldLose(3, 12)))
        val one = lostChangesWarning(SignOutResult.WouldLose(0, 1))
        assertEquals("1 photo would leave this phone.", one.substringBefore(" We"))
        assertTrue("it may not come back" in one)
    }
}
