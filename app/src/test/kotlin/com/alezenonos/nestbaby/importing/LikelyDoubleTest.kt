package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.toRow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import com.alezenonos.nestbaby.logbook.Milk as LoggedMilk
import com.alezenonos.nestbaby.logbook.NappyKind as LoggedNappyKind
import com.alezenonos.nestbaby.logbook.Side as LoggedSide

/**
 * Which new records of a file look like ones already in the log, as the import design says ("Records in both
 * apps"): the same kind of record within 15 minutes, each record here answering for one in the file.
 */
class LikelyDoubleTest {
    private object Me : LogContext {
        override val authorId = "user-me"
        override val familyId = "family-1"
        override val childId = "child-1"

        override fun nameOf(userId: String) = "Someone"
    }

    private val ten = LocalDateTime.of(2026, 12, 25, 10, 0)

    private fun bottle(
        minute: Long = 0,
        milk: LoggedMilk = LoggedMilk.FORMULA,
        id: String = "file-$minute",
    ) = Entry.Bottle(ten.plusMinutes(minute), YOU, 120, milk, id = id)

    private fun doubles(
        file: List<Entry>,
        here: List<Entry>,
        unsaid: Set<String> = emptySet(),
        zone: ZoneId = ZoneOffset.UTC,
    ) = likelyDoubles(file.map { it.toRow(Me, ZoneOffset.UTC) }, here.map { it.toRow(Me, zone) }, Me, zone, unsaid)

    private fun pairs(
        file: List<Entry>,
        here: List<Entry>,
    ) = doubles(file, here).map { it.id to it.here.id }

    private fun alike(
        file: Entry,
        here: Entry,
    ) = doubles(listOf(file), listOf(here)).size == 1

    @Test
    fun `the same kind of record up to 15 minutes away is a likely double`() {
        for (minute in listOf(-15L, 0L, 15L)) {
            assertEquals(listOf("file-$minute" to "h"), pairs(listOf(bottle(minute)), listOf(bottle(id = "h"))))
        }
        for (minute in listOf(-16L, 16L)) {
            assertEquals(emptyList<Any>(), pairs(listOf(bottle(minute)), listOf(bottle(id = "h"))))
        }
    }

    @Test
    fun `both records are kept to show the parent, on the phone's clock`() {
        val nicosia = ZoneId.of("Asia/Nicosia")
        val here = bottle(id = "h").copy(at = ten.plusHours(2), millilitres = 110)
        val double = doubles(listOf(bottle(5)), listOf(here), zone = nicosia).single()
        assertEquals(ten.plusHours(2).plusMinutes(5), double.inFile.at)
        assertEquals("Bottle · 120 ml" to "Bottle · 110 ml", double.inFile.title to double.here.title)
        assertEquals(ten.plusHours(2), double.here.at)
    }

    @Test
    fun `a record here answers for one record of the file, the nearest`() {
        assertEquals(listOf("file-2" to "h"), pairs(listOf(bottle(12), bottle(2)), listOf(bottle(id = "h"))))
        // Two feeds close together, logged in both apps.
        val here = listOf(bottle(0, id = "h0"), bottle(10, id = "h10"))
        assertEquals(listOf("file-11" to "h10", "file-1" to "h0"), pairs(listOf(bottle(1), bottle(11)), here))
        assertEquals(listOf("file-1" to "h0"), pairs(listOf(bottle(1)), here))
    }

    @Test
    fun `different kinds of record are never doubles`() {
        val all =
            listOf(
                bottle(),
                Entry.Breastfeed(ten, YOU, LoggedSide.LEFT, 10),
                Entry.Solids(ten, YOU, "Oats"),
                Entry.Nappy(ten, YOU, LoggedNappyKind.WET, rash = false),
                Entry.Medicine(ten, YOU, "Paracetamol", "2.5", DoseUnit.ML),
                Entry.Temperature(ten, YOU, 378),
                Entry.Vaccine(ten, YOU, "MMR"),
                Entry.Cream(ten, YOU, "Zinc"),
                Entry.Growth(ten, YOU, grams = 5240),
            )
        for (file in all) for (here in all) assertEquals(file === here, alike(file, here), "$file and $here")
    }

    @Test
    fun `bottles of different milk are two feeds, unless the file does not say which milk`() {
        val expressed = bottle(id = "h", milk = LoggedMilk.EXPRESSED)
        assertEquals(0, doubles(listOf(bottle()), listOf(expressed)).size)
        val unsaid = doubles(listOf(bottle()), listOf(expressed), unsaid = setOf("file-0")).single()
        assertEquals(false, unsaid.saysMilk)
        assertEquals(true, doubles(listOf(bottle()), listOf(bottle(id = "h"))).single().saysMilk)
    }

    @Test
    fun `the two sides of a breastfeed are not doubles of each other`() {
        val left = Entry.Breastfeed(ten, YOU, LoggedSide.LEFT, 10)
        assertEquals(true, alike(left, left.copy(minutes = 12, id = "h")))
        assertEquals(false, alike(left, left.copy(side = LoggedSide.RIGHT, id = "h")))
    }

    @Test
    fun `a wet nappy is not a double of a dirty one`() {
        val nappy = { kind: LoggedNappyKind -> Entry.Nappy(ten, YOU, kind, rash = false) }
        assertEquals(true, alike(nappy(LoggedNappyKind.DIRTY), nappy(LoggedNappyKind.BOTH)))
        assertEquals(false, alike(nappy(LoggedNappyKind.WET), nappy(LoggedNappyKind.DIRTY)))
    }

    // Leaving out a real dose would hide it from whoever gives the next one.
    @Test
    fun `only the same medicine is a double`() {
        val dose = Entry.Medicine(ten, YOU, "Paracetamol", "2.5", DoseUnit.ML)
        assertEquals(true, alike(dose, dose.copy(name = " paracetamol ")))
        assertEquals(false, alike(dose, dose.copy(name = "Ibuprofen")))
    }

    @Test
    fun `vaccines and creams are told apart by name, a temperature by its reading`() {
        val vaccine = Entry.Vaccine(ten, YOU, "MMR")
        assertEquals(true, alike(vaccine, vaccine.copy(name = "mmr")))
        assertEquals(false, alike(vaccine, vaccine.copy(name = "MenB")))
        val cream = Entry.Cream(ten, YOU, "Zinc")
        assertEquals(true, alike(cream, cream.copy(name = "zinc")))
        assertEquals(false, alike(cream, cream.copy(name = "Sun cream")))
        val reading = Entry.Temperature(ten, YOU, 385)
        assertEquals(true, alike(reading, reading.copy(id = "h")))
        assertEquals(false, alike(reading, reading.copy(tenths = 379)))
    }

    @Test
    fun `a record that cannot be read is no double`() {
        val good = bottle().toRow(Me, ZoneOffset.UTC)
        val bad = listOf(good.copy(id = "b", details = "x"), good.copy(id = "c", occurredAt = "x"))
        assertEquals(emptyList<Any>(), likelyDoubles(listOf(good), bad, Me, ZoneOffset.UTC, emptySet()))
        assertEquals(emptyList<Any>(), likelyDoubles(bad, listOf(good), Me, ZoneOffset.UTC, emptySet()))
    }
}
