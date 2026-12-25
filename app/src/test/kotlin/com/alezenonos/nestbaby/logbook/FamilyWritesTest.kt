package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyWritesTest {
    private class Context(
        override val familyId: String,
        override val authorId: String = "user-me",
    ) : LogContext {
        override val childId = "child-1"

        override fun nameOf(userId: String) = "Someone"
    }

    // The tabs appear once the phone knows the family, but the store learns it through its own
    // listener, a moment later: a change made in that moment must still be saved.
    @Test
    fun `a change made just before the family is known is saved in it`() =
        runTest {
            val context = MutableStateFlow<Context?>(null)
            val writes = FamilyWrites(context, backgroundScope)
            val saved = mutableListOf<String>()

            writes.write { saved += "first in ${it.familyId}" }
            runCurrent()
            advanceTimeBy(500)
            context.value = Context("family-1")
            runCurrent()

            assertEquals(listOf("first in family-1"), saved)
        }

    @Test
    fun `changes made while waiting for the family keep their order`() =
        runTest {
            val context = MutableStateFlow<Context?>(null)
            val writes = FamilyWrites(context, backgroundScope)
            val saved = mutableListOf<String>()

            writes.write { saved += "first" }
            writes.write { saved += "second" }
            context.value = Context("family-1")
            writes.write { saved += "third" }
            runCurrent()

            assertEquals(listOf("first", "second", "third"), saved)
        }

    // Nobody can log while signed out; a change that somehow comes then is not kept for whoever signs in later.
    @Test
    fun `a change made while nobody is signed in is dropped`() =
        runTest {
            val context = MutableStateFlow<Context?>(null)
            val writes = FamilyWrites(context, backgroundScope)
            val saved = mutableListOf<String>()

            writes.write { saved += "while signed out" }
            runCurrent()
            advanceTimeBy(FAMILY_WAIT_MILLIS + 1)
            context.value = Context("family-1")
            runCurrent()

            assertEquals(emptyList<String>(), saved)
        }

    // Each change's wait starts when it is made, not when the changes before it are done waiting.
    @Test
    fun `changes waiting together are all dropped once the wait has passed`() =
        runTest {
            val context = MutableStateFlow<Context?>(null)
            val writes = FamilyWrites(context, backgroundScope)
            val saved = mutableListOf<String>()

            writes.write { saved += "first" }
            writes.write { saved += "second" }
            runCurrent()
            advanceTimeBy(FAMILY_WAIT_MILLIS + 1_000)
            context.value = Context("family-1")
            runCurrent()

            assertEquals(emptyList<String>(), saved)
        }

    @Test
    fun `a change made just within the wait is saved`() =
        runTest {
            val context = MutableStateFlow<Context?>(null)
            val writes = FamilyWrites(context, backgroundScope)
            val saved = mutableListOf<String>()

            writes.write { saved += "just in time" }
            runCurrent()
            advanceTimeBy(FAMILY_WAIT_MILLIS - 1)
            context.value = Context("family-1")
            runCurrent()

            assertEquals(listOf("just in time"), saved)
        }

    @Test
    fun `a change made in one family is not saved after moving to another`() =
        runTest {
            val context = MutableStateFlow<Context?>(Context("family-1"))
            val writes = FamilyWrites(context, backgroundScope)
            val saved = mutableListOf<String>()

            writes.write { saved += "in ${it.familyId}" }
            context.value = Context("family-2")
            runCurrent()

            assertEquals(emptyList<String>(), saved)
        }

    private companion object {
        // The spec: the store waits two seconds for the family, far longer than its listener lags.
        const val FAMILY_WAIT_MILLIS = 2_000L
    }
}
