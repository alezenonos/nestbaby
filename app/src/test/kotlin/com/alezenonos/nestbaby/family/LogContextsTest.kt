package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.sync.AuthState
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class LogContextsTest {
    private val view =
        FamilyView(
            userId = "sam",
            familyId = "fam",
            childId = "child",
            childName = "Mia",
            birthDate = LocalDate.of(2026, 10, 16),
            isOwner = false,
            members =
                listOf(
                    FamilyMember("alex", "Alex", "owner", LocalDate.of(2026, 10, 16)),
                    FamilyMember("sam", "Sam", "parent", LocalDate.of(2026, 10, 17)),
                ),
        )

    @Test
    fun `entries are logged by the signed-in parent into their family and its baby`() {
        val context: LogContext = view
        assertEquals(listOf("sam", "fam", "child"), listOf(context.authorId, context.familyId, context.childId))
    }

    @Test
    fun `a parent in the family is named, anyone else is Someone`() {
        val context: LogContext = view
        assertEquals(listOf("Alex", "Someone"), listOf(context.nameOf("alex"), context.nameOf("gone")))
    }

    @Test
    fun `there is nowhere to log until a parent is signed in and their family is on the phone`() =
        runTest {
            val auth = flowOf(AuthState.Unknown, AuthState.SignedOut, AuthState.SignedIn("sam"))
            assertEquals(listOf(null), logContexts(auth) { flowOf(null) }.toList())
        }

    @Test
    fun `signing in with a family opens its log and signing out closes it`() =
        runTest {
            val auth = flowOf(AuthState.SignedIn("sam"), AuthState.SignedOut)
            val asked = mutableListOf<String>()
            val seen =
                logContexts(auth) { userId ->
                    asked += userId
                    flowOf(view)
                }.toList()
            assertEquals(listOf(view, null), seen)
            assertEquals(listOf("sam"), asked)
        }

    @Test
    fun `photos are for a parent, not for a guest`() =
        runTest {
            val guest = view.copy(members = listOf(FamilyMember("sam", "Sam", "guest", LocalDate.of(2026, 10, 17))))
            val nobodyKnown =
                object : LogContext by view {
                    override fun nameOf(userId: String) = "Someone"
                }
            assertEquals(listOf(view, null), flowOf(view, guest, nobodyKnown).forParents().toList())
        }

    @Test
    fun `a session that fails to refresh offline keeps the signed-in parent's log open`() =
        runTest {
            val auth = flowOf(AuthState.SignedIn("sam"), AuthState.Unknown)
            assertEquals(listOf(view), logContexts(auth) { flowOf(view) }.toList())
        }
}
