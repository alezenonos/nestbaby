package com.alezenonos.nestbaby.reports

import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.InMemoryMemoryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.reminders.MemoryKeyValues
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class CountedTest {
    @TempDir lateinit var folder: File

    private val store = MemoryKeyValues()
    private lateinit var reports: Reports

    @BeforeEach
    fun switchOn() {
        val writer = ReportWriter("key", PhoneFacts("0.4.0", "16", "Google", "Pixel 9"))
        reports = Reports(store, ReportQueue(folder), writer)
        reports.signedIn(isParent = true)
        reports.choose(crashes = false, usage = true)
    }

    private fun week() = checkNotNull(store.get("week")?.let(WeekCount::read))

    private fun view(guest: Boolean): FamilyView {
        val member = FamilyMember("u1", "Sam", if (guest) "guest" else "parent", joinedOn = null)
        return FamilyView("u1", "f1", "c1", "Mia", LocalDate.of(2026, 10, 1), isOwner = !guest, listOf(member))
    }

    @Test
    fun `an entry is saved and counted`() {
        val entries = InMemoryEntryStore(Logbook(emptyList()))
        val before = week()
        val nappy = Entry.Nappy(LocalDateTime.of(2027, 1, 11, 3, 40), "You", NappyKind.WET, rash = false)
        CountedEntries(entries, reports).add(nappy)
        assertEquals(1, entries.book.value.entries.size)
        assertEquals(before.saved(nappy), week())
    }

    @Test
    fun `the side a feed switches to is saved and counted`() {
        val at = LocalDateTime.of(2027, 1, 11, 3, 40)
        val left = Entry.Breastfeed(at, "You", Side.LEFT, null)
        val entries = InMemoryEntryStore(Logbook(listOf(left)))
        val before = week()
        val right = Entry.Breastfeed(at.plusMinutes(10), "You", Side.RIGHT, null)
        CountedEntries(entries, reports).switchSide(left.copy(minutes = 10), "You", left, right)
        assertEquals(2, entries.book.value.entries.size)
        assertEquals(before.saved(right), week())
    }

    @Test
    fun `a memory is saved and counted as used`() {
        val memories = InMemoryMemoryStore(emptyList())
        val before = week()
        CountedMemories(memories, reports).add(Memory("First smile", LocalDate.of(2027, 1, 11), "You"))
        assertEquals(1, memories.memories.value.size)
        assertEquals(before.used(Part.MEMORIES), week())
    }

    @Test
    fun `a parent who signs out and in again is told of again`() =
        runTest {
            val parent = view(guest = false)
            assertEquals(listOf(true, true), flowOf(null, parent, parent, null, parent).parents().toList())
        }

    @Test
    fun `a guest is told of as no parent`() =
        runTest {
            assertEquals(listOf(true, false), flowOf(view(guest = false), view(guest = true)).parents().toList())
        }
}
