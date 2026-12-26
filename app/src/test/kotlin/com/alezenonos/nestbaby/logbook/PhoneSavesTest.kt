package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.io.IOException

/** Issues 136 and 137: a change this phone could not save, or has not saved yet, is never lost in silence. */
@OptIn(ExperimentalCoroutinesApi::class)
class PhoneSavesTest {
    private class Family(
        override val familyId: String,
    ) : LogContext {
        override val authorId = "user-me"
        override val childId = "child-1"

        override fun nameOf(userId: String) = "Someone"
    }

    private val saves = PhoneSaves()
    private val family = MutableStateFlow<LogContext?>(Family("family-1"))
    private val saved = mutableListOf<String>()
    private var full = true

    private fun TestScope.writes() = FamilyWrites(family, backgroundScope + saves)

    /** A change that fails while the phone is full. */
    private fun FamilyWrites.change(
        name: String,
        vararg about: String,
    ) = write(*about) {
        if (full) throw IOException("database or disk is full")
        saved += name
    }

    @Test
    fun `a change the phone could not save is counted and saved when tried again`() =
        runTest {
            val writes = writes()
            writes.change("dose", "e1")
            runCurrent()
            assertEquals(1, saves.unsaved.value.count)

            full = false
            saves.retry()
            runCurrent()
            assertEquals(listOf("dose"), saved)
            assertEquals(0, saves.unsaved.value.count)
        }

    @Test
    fun `a change that fails again stays, and that is told again`() =
        runTest {
            val writes = writes()
            writes.change("dose", "e1")
            runCurrent()
            val told = saves.unsaved.value
            saves.retry()
            runCurrent()
            assertEquals(1, saves.unsaved.value.count)
            assertFalse(told == saves.unsaved.value)
        }

    @Test
    fun `the next change tries the one before it again first`() =
        runTest {
            val writes = writes()
            writes.change("feed", "e1")
            runCurrent()
            full = false
            writes.change("nappy", "e2")
            runCurrent()
            assertEquals(listOf("feed", "nappy"), saved)
            assertEquals(0, saves.unsaved.value.count)
        }

    @Test
    fun `a change to an entry not saved yet waits for it, and other entries do not`() =
        runTest {
            val writes = writes()
            writes.change("start", "e1")
            runCurrent()
            val told = saves.unsaved.value
            // Were the stop saved alone, it would change nothing, and the start saved later would run for ever.
            writes.write("e1") { saved += "stop" }
            writes.write("e2") { saved += "nappy" }
            runCurrent()
            assertEquals(listOf("nappy"), saved)
            assertEquals(2, saves.unsaved.value.count)
            assertFalse(told == saves.unsaved.value)

            full = false
            saves.retry()
            runCurrent()
            assertEquals(listOf("nappy", "start", "stop"), saved)
        }

    @Test
    fun `an old failure is not told again when a new change is saved`() =
        runTest {
            val writes = writes()
            writes.change("dose", "e1")
            runCurrent()
            val told = saves.unsaved.value
            writes.write("e2") { saved += "nappy" }
            runCurrent()
            assertEquals(told, saves.unsaved.value)
        }

    @Test
    fun `changes that name no entry keep their order`() =
        runTest {
            val writes = writes()
            writes.change("girl")
            runCurrent()
            writes.write { saved += "boy" }
            runCurrent()
            assertEquals(emptyList<String>(), saved)
            full = false
            saves.retry()
            runCurrent()
            assertEquals(listOf("girl", "boy"), saved)
        }

    @Test
    fun `what is unsaved is known only once the changes on their way are done`() =
        runTest {
            val writes = writes()
            val slow = CompletableDeferred<Unit>()
            writes.write("e1") { slow.await() }
            writes.change("dose", "e2")
            val answer = backgroundScope.async { saves.settled() }
            runCurrent()
            assertFalse(answer.isCompleted)

            slow.complete(Unit)
            runCurrent()
            assertEquals(1, answer.getCompleted())
        }

    @Test
    fun `every store's unsaved changes are counted together`() =
        runTest {
            val (entries, memories) = writes() to writes()
            entries.change("dose", "e1")
            memories.change("smile", "m1")
            runCurrent()
            assertEquals(2, saves.settled())
            full = false
            saves.retry()
            assertEquals(0, saves.settled())
            assertEquals(setOf("dose", "smile"), saved.toSet())
        }

    @Test
    fun `signing out forgets what was not saved`() =
        runTest {
            val writes = writes()
            writes.change("dose", "e1")
            runCurrent()
            saves.forget()
            runCurrent()
            assertEquals(0, saves.unsaved.value.count)
            full = false
            saves.retry()
            runCurrent()
            assertEquals(emptyList<String>(), saved)
        }

    @Test
    fun `a change not saved in one family is never saved in another`() =
        runTest {
            val writes = writes()
            writes.change("dose", "e1")
            runCurrent()
            family.value = Family("family-2")
            full = false
            saves.retry()
            runCurrent()
            assertEquals(emptyList<String>(), saved)
            assertEquals(0, saves.unsaved.value.count)
        }

    @Test
    fun `the parent is told what was not saved and how to keep it`() {
        assertEquals(
            "This phone couldn't save your last change. Its storage may be full. Free some space, then try again. " +
                "Keep the app open until then, or the change is lost.",
            notSavedText(1),
        )
        assertEquals(
            "This phone couldn't save your last 3 changes. Its storage may be full. Free some space, then try " +
                "again. Keep the app open until then, or the changes are lost.",
            notSavedText(3),
        )
    }
}
