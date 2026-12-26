package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.plus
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

    // Issue 187: at 2,001 ms the change was gone without a word.
    @Test
    fun `C4 a change is saved once, however long the family takes`() =
        listOf(0L, 1_999L, FAMILY_WAIT_MILLIS, 2_001L, 60_000L).forEach { late ->
            runTest {
                val context = MutableStateFlow<Context?>(null)
                val saves = PhoneSaves()
                val writes = FamilyWrites(context, backgroundScope + saves)
                val saved = mutableListOf<String>()

                writes.write("e1") { saved += "dose in ${it.familyId}" }
                writes.write("e2") { saved += "nappy in ${it.familyId}" }
                runCurrent()
                advanceTimeBy(late)
                context.value = Context("family-1")
                runCurrent()

                assertEquals(listOf("dose in family-1", "nappy in family-1"), saved, "after $late ms")
                assertEquals(0, saves.unsaved.value.count, "after $late ms")
            }
        }

    @Test
    fun `C4 a parent is told once when the family takes too long, and not again when it is saved`() =
        runTest {
            val context = MutableStateFlow<Context?>(null)
            val saves = PhoneSaves()
            val writes = FamilyWrites(context, backgroundScope + saves)

            writes.write("e1") {}
            runCurrent()
            advanceTimeBy(FAMILY_WAIT_MILLIS - 1)
            runCurrent()
            assertEquals(UnsavedChanges(), saves.unsaved.value)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(UnsavedChanges(count = 1, told = 1), saves.unsaved.value)

            context.value = Context("family-1")
            runCurrent()
            assertEquals(UnsavedChanges(count = 0, told = 1), saves.unsaved.value)
        }

    @Test
    fun `C4 a change made in a known family is kept while the family is unknown for a moment`() =
        runTest {
            val context = MutableStateFlow<Context?>(Context("family-1"))
            val writes = FamilyWrites(context, backgroundScope)
            val saved = mutableListOf<String>()

            writes.write { saved += "in ${it.familyId}" }
            context.value = null
            runCurrent()
            assertEquals(emptyList<String>(), saved)
            context.value = Context("family-1")
            runCurrent()

            assertEquals(listOf("in family-1"), saved)
        }

    // The next person to sign in on this phone never gets the last one's changes, waiting or kept.
    @Test
    fun `C4 a change still without a family at sign-out is never saved`() =
        listOf(0L, 1_000L, FAMILY_WAIT_MILLIS + 1).forEach { late ->
            runTest {
                val context = MutableStateFlow<Context?>(null)
                val saves = PhoneSaves()
                val writes = FamilyWrites(context, backgroundScope + saves)
                val saved = mutableListOf<String>()

                writes.write { saved += "from the one who left" }
                runCurrent()
                advanceTimeBy(late)
                saves.forget()
                context.value = Context("family-1", "user-next")
                writes.write { saved += "from ${it.authorId}" }
                runCurrent()
                advanceTimeBy(FAMILY_WAIT_MILLIS + 1)

                assertEquals(listOf("from user-next"), saved, "signed out after $late ms")
                assertEquals(0, saves.unsaved.value.count)
            }
        }

    @Test
    fun `a change made by one parent is not saved for another`() =
        runTest {
            val context = MutableStateFlow<Context?>(Context("family-1"))
            val writes = FamilyWrites(context, backgroundScope)
            val saved = mutableListOf<String>()

            writes.write { saved += "by ${it.authorId}" }
            context.value = Context("family-1", "user-next")
            runCurrent()

            assertEquals(emptyList<String>(), saved)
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
