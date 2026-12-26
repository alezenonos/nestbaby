package com.alezenonos.nestbaby.ui

import androidx.compose.material3.SnackbarHostState
import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.FeedTimer
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.reports.Part
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.coroutines.EmptyCoroutineContext

/** What the tabs show to whom: the reminder to save a copy, the nappy photos, the names. */
class ShownTest {
    private val today = LocalDate.of(2026, 12, 26)
    private val alex = FamilyMember("alex", "Alex", "owner", joinedOn = null)
    private val sam = FamilyMember("sam", "Sam", "parent", joinedOn = null)
    private val gran = FamilyMember("gran", "Gran", "guest", joinedOn = null, relationship = "grandmother")
    private val tapped = mutableListOf<String>()
    private val photos = ShownPhotos(emptyMap(), PhotoArt({ _, _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> }))

    private fun shown(
        vararg members: FamilyMember,
        me: FamilyMember = alex,
        copies: CopyNews = CopyNews(),
    ): Shown {
        val born = LocalDate.of(2026, 10, 16)
        val view = FamilyView(me.userId, "family-1", "child-1", "Mia", born, me == alex, members.toList())
        val open = Openers(onCopy = { tapped += "copy" }, copies = copies)
        val invites = Invites({ tapped += "parent" }, { tapped += "guest" })
        val family = FamilyTab(view, invites, onSignOut = {}, open = open)
        val memory = Memory("First smile", LocalDate.of(2026, 12, 18), "Alex")
        return Shown(today.atTime(9, 0), Logbook(emptyList()), family, memories = listOf(memory), photos = photos)
    }

    private fun news(
        missing: Int,
        due: LocalDate = today,
    ) = CopyNews(missing, { !it.isBefore(due) }) { tapped += "later" }

    @Test
    fun `the reminder says how many photos are in no copy, and its buttons save one or hide it`() {
        val page = shown(alex, sam, copies = news(missing = 12)).page()
        assertEquals(listOf("First smile"), page.months.flatMap { it.memories }.map { it.title })
        assertEquals(LocalDate.of(2026, 10, 16), page.born)
        val reminder = page.reminder!!
        assertEquals(12, reminder.count)
        assertTrue(reminder.shared)
        reminder.onSave()
        reminder.onLater()
        assertEquals(listOf("copy", "later"), tapped)
        assertFalse(shown(alex, gran, copies = news(missing = 12)).page().reminder!!.shared, "a guest gets no photos")
    }

    @Test
    fun `nothing is asked when every photo is in a copy, in the quiet week, or without a family`() {
        assertNull(shown(alex, copies = news(missing = 0)).page().reminder)
        assertNull(shown(alex, copies = news(missing = 12, due = today.plusDays(1))).page().reminder)
        assertNull(shown(alex).page().reminder)
        assertNull(Shown(today.atTime(9, 0), Logbook(emptyList())).page().reminder)
    }

    @Test
    fun `a guest sees nothing of the nappy photos, both parents do`() {
        assertNotNull(shown(alex, sam, gran).nappyPhotos)
        assertNotNull(shown(alex, sam, gran, me = sam).nappyPhotos)
        assertTrue(shown(alex, sam, gran, me = gran).guest)
        assertNull(shown(alex, sam, gran, me = gran).nappyPhotos)
    }

    @Test
    fun `the other parent is never the one signed in, or a guest`() {
        assertEquals("Sam", shown(alex, gran, sam).otherParent)
        assertEquals("Alex", shown(alex, gran, sam, me = sam).otherParent)
        assertNull(shown(alex, gran).otherParent)
    }

    @Test
    fun `without a family it is the sample baby's log`() {
        val sample = Shown(today.atTime(9, 0), Logbook(emptyList()))
        assertEquals("Mia" to LocalDate.of(2026, 10, 16), sample.babyName to sample.born)
        assertFalse(sample.guest)
        assertNull(sample.otherParent)
    }

    @Test
    fun `a guest gets neither the printing page nor the nappy photos`() {
        val store = InMemoryEntryStore(Logbook(emptyList()))
        val none = CoroutineScope(EmptyCoroutineContext)
        val quick = QuickLog(store, FeedTimer(store), SnackbarHostState(), none, kinds = null) {}
        val actions = MainActions({}, {}, {}, {}, FeedCardActions({}, {}, {}), quick)
        val parent = shown(alex, sam, gran)
        val guest = shown(alex, sam, gran, me = gran)
        val pages = listOf(Over.GROWTH, Over.PRINT, Over.NAPPY_PHOTOS)
        assertEquals(pages, Over.entries.filter { pageOver(it, parent, actions) != null })
        assertEquals(listOf(Over.GROWTH), Over.entries.filter { pageOver(it, guest, actions) != null })
        assertNull(pageOver(null, parent, actions))
    }

    /** Private reports design: forms left unsaved are counted for feeding, nappies, growth and memories only. */
    @Test
    fun `leaving a form counts under its part, except the timer and health`() {
        val counted = setOf(Part.FEEDING, Part.NAPPIES, Part.GROWTH, Part.MEMORIES)
        assertEquals(counted, LogChoice.entries.mapNotNull { it.part }.toSet())
        val silent = listOf(LogChoice.TIMER, LogChoice.MEDICINE, LogChoice.TEMPERATURE, LogChoice.VACCINE)
        assertEquals(silent, LogChoice.entries.filter { it.part == null })
    }
}
