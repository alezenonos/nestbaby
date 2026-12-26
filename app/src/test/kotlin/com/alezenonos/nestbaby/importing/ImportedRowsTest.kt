package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.logbook.ANOTHER_APP
import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.lastFeed
import com.alezenonos.nestbaby.logbook.startsAFeed
import com.alezenonos.nestbaby.logbook.toEntry
import com.alezenonos.nestbaby.logbook.toMemory
import com.alezenonos.nestbaby.logbook.withLogger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import com.alezenonos.nestbaby.logbook.Logbook as Book
import com.alezenonos.nestbaby.logbook.Milk as LoggedMilk
import com.alezenonos.nestbaby.logbook.NappyKind as LoggedNappyKind
import com.alezenonos.nestbaby.logbook.Side as LoggedSide

/** What each kind of row in the file becomes in the log. Every row here is made up. */
class ImportedRowsTest {
    private val athens = ZoneId.of("Europe/Athens")
    private val noon = Instant.parse("2026-11-02T10:00:00Z")
    private val shownNoon = LocalDateTime.of(2026, 11, 2, 12, 0)

    private class Context(
        override val familyId: String = "family-1",
    ) : LogContext {
        override val authorId = "user-me"
        override val childId = "child-1"

        override fun nameOf(userId: String) = "Someone"
    }

    private val me = Context()

    private fun event(
        details: EntryDetails,
        note: String? = null,
        photo: String? = null,
        id: String = "row-1",
    ) = ImportedEntry(id, noon, athens, "Sam", note, photo, details)

    private fun memory(
        title: String = "First smile",
        note: String? = null,
        photo: String? = null,
        id: String = "m-1",
    ) = ImportedMemory(id, title, LocalDate.of(2026, 11, 20), "Sam", note, photo)

    private fun result(
        vararg events: ImportedEntry,
        memories: List<ImportedMemory> = emptyList(),
        setAside: List<SetAsideRow> = emptyList(),
        skipped: List<SkippedRow> = emptyList(),
    ) = ImportResult(null, events.toList(), memories, setAside, skipped)

    private fun rows(
        vararg events: ImportedEntry,
        milk: LoggedMilk? = null,
        context: LogContext = me,
    ) = result(*events).toRows(context, "import-1", milk)

    private fun entries(
        vararg events: ImportedEntry,
        milk: LoggedMilk? = null,
    ): List<Entry> = rows(*events, milk = milk).entries.map { it.toEntry(me, athens)!! }

    @Test
    fun `a formula bottle keeps its time, amount, brand and note`() {
        val bottle =
            entries(event(Bottle(listOf(MilkPortion(Milk.FORMULA, 119.6)), "Brand A"), note = "Sleepy"))
                .single() as Entry.Bottle
        assertEquals(shownNoon, bottle.at)
        assertEquals(120, bottle.millilitres)
        assertEquals(LoggedMilk.FORMULA, bottle.milk)
        assertEquals("Brand A", bottle.brand)
        assertEquals("Sleepy", bottle.note)
        assertEquals(ANOTHER_APP, bottle.by)
    }

    @Test
    fun `a mixed bottle becomes one bottle per milk, the brand on the formula only`() {
        val portions = listOf(MilkPortion(Milk.BREAST_MILK, 20.0), MilkPortion(Milk.FORMULA, 90.0))
        val bottles = entries(event(Bottle(portions, "Brand A"))).map { it as Entry.Bottle }
        val milks = bottles.map { it.milk to it.millilitres }
        assertEquals(listOf(LoggedMilk.EXPRESSED to 20, LoggedMilk.FORMULA to 90), milks)
        assertEquals(listOf("", "Brand A"), bottles.map { it.brand })
        assertEquals(2, bottles.map { it.id }.toSet().size)
    }

    // Issue 143: it was one feed of 110 ml, whatever it takes to keep both amounts.
    @Test
    fun `a mixed bottle counts as one feed with all its millilitres`() {
        val portions = listOf(MilkPortion(Milk.BREAST_MILK, 20.0), MilkPortion(Milk.FORMULA, 90.0))
        val book = Book(entries(event(Bottle(portions, "Brand A"))))
        val day = book.summary(shownNoon.toLocalDate())
        assertEquals(1 to 110, day.feeds to day.bottleMillilitres)
        assertEquals(shownNoon, book.lastFeed()?.at)
    }

    @Test
    fun `two imported bottles of one milk, or at two times, are two feeds`() {
        val bottle = Entry.Bottle(shownNoon, "Sam", 90, LoggedMilk.FORMULA, imported = true)
        val expressed = bottle.copy(milk = LoggedMilk.EXPRESSED, id = "other")
        val feeds = { other: Entry.Bottle -> Book(listOf(bottle, other)).summary(shownNoon.toLocalDate()).feeds }
        assertEquals(1, feeds(expressed))
        assertEquals(2, feeds(bottle.copy(id = "other")))
        assertEquals(2, feeds(expressed.copy(at = shownNoon.plusMinutes(1))))
        assertEquals(2, feeds(expressed.copy(imported = false)), "logged here, so a feed of its own")
        assertEquals(1, Book(listOf(bottle)).summary(shownNoon.toLocalDate()).feeds)
    }

    // Issue 191.
    @Test
    fun `C3 two bottles of the file at one moment are two feeds, and one of both milks is one`() {
        val breast = Bottle(listOf(MilkPortion(Milk.BREAST_MILK, 90.0)), null)
        val formula = Bottle(listOf(MilkPortion(Milk.FORMULA, 90.0)), null)
        val mixed = Bottle(listOf(MilkPortion(Milk.BREAST_MILK, 20.0), MilkPortion(Milk.FORMULA, 40.0)), null)
        val counts = { rows: List<EntryRow> ->
            val day = Book(rows.map { it.toEntry(me, athens)!! }).summary(shownNoon.toLocalDate())
            day.feeds to day.bottleMillilitres
        }
        val two = rows(event(breast, id = "1"), event(formula, id = "2")).entries
        assertEquals(2 to 180, counts(two))
        assertEquals(3 to 240, counts(two + rows(event(mixed, id = "3")).entries))
        assertEquals("90 ml", Book(two.map { it.toEntry(me, athens)!! }).lastFeed()?.amount)

        // Brought in before the app kept which bottle was which: only the time is known, so they stay one.
        assertEquals(1 to 180, counts(two.map { it.copy(details = withoutExtras(it.details)) }))
    }

    @Test
    fun `an edited bottle of both milks is still one feed`() {
        val mixed = Bottle(listOf(MilkPortion(Milk.BREAST_MILK, 20.0), MilkPortion(Milk.FORMULA, 90.0)), null)
        val (breast, formula) = entries(event(mixed)).map { it as Entry.Bottle }
        val book = Book(listOf(breast, formula)).replace(formula.copy(millilitres = 100))
        assertEquals("120 ml", book.lastFeed()?.amount)
        assertEquals(1, book.summary(shownNoon.toLocalDate()).feeds)
    }

    private fun withoutExtras(details: String): String {
        val fields = Json.parseToJsonElement(details).jsonObject
        return JsonObject(fields - "imported").toString()
    }

    // A saved copy names who logged each bottle here, so its two bottles of one moment are two, as before.
    @Test
    fun `two bottles logged here and brought back from a copy are still two feeds`() {
        val portions = listOf(MilkPortion(Milk.BREAST_MILK, 20.0), MilkPortion(Milk.FORMULA, 90.0))
        val rows = rows(event(Bottle(portions, null))).entries
        val back = rows.map { it.copy(details = withLogger(it.details, "user-me")) }
        val book = Book(back.map { it.toEntry(me, athens)!! })
        assertEquals(2, book.summary(shownNoon.toLocalDate()).feeds)
    }

    @Test
    fun `a bottle without an amount says so`() {
        val bottle = entries(event(Bottle(listOf(MilkPortion(Milk.BREAST_MILK, null)), null))).single()
        assertEquals("Bottle · amount not recorded", bottle.title)
    }

    @Test
    fun `a bottle that does not say which milk takes the parent's answer`() {
        val unknown = event(Bottle(listOf(MilkPortion(Milk.UNSPECIFIED, 80.0)), null))
        assertEquals(mapOf("bottle that does not say which milk" to 1), rows(unknown).leftOut)
        val bottle = entries(unknown, milk = LoggedMilk.EXPRESSED).single() as Entry.Bottle
        assertEquals(LoggedMilk.EXPRESSED, bottle.milk)
        assertEquals(80, bottle.millilitres)
    }

    @Test
    fun `an unsaid milk with a formula's name is formula, without asking`() {
        val named = event(Bottle(listOf(MilkPortion(Milk.UNSPECIFIED, 80.0)), "Brand A"))
        assertEquals(LoggedMilk.FORMULA, (entries(named).single() as Entry.Bottle).milk)
    }

    @Test
    fun `a breastfeed on both sides is one feed of two sides, in the order they were given`() {
        val sides = entries(event(Breastfeed(Side.RIGHT, Side.LEFT, leftSeconds = 301, rightSeconds = 600)))
        val (first, second) = sides.map { it as Entry.Breastfeed }
        assertEquals(LoggedSide.RIGHT to 10, first.side to first.minutes)
        assertEquals(shownNoon to shownNoon.plusMinutes(10), first.at to first.ended)
        assertEquals(LoggedSide.LEFT to 6, second.side to second.minutes)
        assertEquals(shownNoon.plusMinutes(10), second.at)
        assertEquals(shownNoon.plusSeconds(901), second.ended)
        val book = Book(sides)
        assertEquals(listOf(true, false), listOf(first, second).map(book::startsAFeed))
    }

    @Test
    fun `a breastfeed on both sides that says only where it ended starts on the other`() {
        val sides = entries(event(Breastfeed(null, Side.RIGHT, leftSeconds = 60, rightSeconds = 60)))
        assertEquals(listOf(LoggedSide.LEFT, LoggedSide.RIGHT), sides.map { (it as Entry.Breastfeed).side })
    }

    @Test
    fun `a breastfeed on one side is one entry on the side that has the time`() {
        val timed = Breastfeed(null, null, leftSeconds = 0, rightSeconds = 90)
        val feed = entries(event(timed)).single() as Entry.Breastfeed
        assertEquals(LoggedSide.RIGHT to 2, feed.side to feed.minutes)
    }

    @Test
    fun `a breastfeed without a length is over, and says its length was not recorded`() {
        val feed = entries(event(Breastfeed(Side.LEFT, null, 0, 0))).single() as Entry.Breastfeed
        assertEquals(false, feed.running)
        assertEquals("length not recorded", feed.detail)
        assertEquals(LoggedSide.LEFT, feed.side)
    }

    @Test
    fun `a breastfeed with neither a side nor a length is left out`() {
        val rows = rows(event(Breastfeed(null, null, 0, 0)))
        assertEquals(emptyList<Any>(), rows.entries)
        assertEquals(mapOf("breastfeed without a side or a length" to 1), rows.leftOut)
    }

    @Test
    fun `each dose of a medicine is its own entry, as written`() {
        val doses = listOf(Dose("Paracetamol", 2.5, "ML"), Dose("Vitamin D", 5.0, "DROPS"))
        val medicines = entries(event(Medicine(doses))).map { it as Entry.Medicine }
        assertEquals(
            listOf(Triple("Paracetamol", "2.5", DoseUnit.ML), Triple("Vitamin D", "5", DoseUnit.DROPS)),
            medicines.map { Triple(it.name, it.amount, it.unit) },
        )
    }

    @Test
    fun `C3 a dose in drops, which the file calls DROP, is kept as written`() {
        val medicine = entries(event(Medicine(listOf(Dose("Vitamin D", 4.0, "DROP"))))).single()
        assertEquals("4 drops", medicine.detail)
    }

    @Test
    fun `a medicine without a dose says so, and never shows one`() {
        val medicine = entries(event(Medicine(listOf(Dose("Vitamin D", null, null))))).single()
        assertEquals("dose not recorded", medicine.detail)
        assertEquals("Vitamin D dose not recorded", medicine.brief)
    }

    @Test
    fun `a dose in a unit the app does not have is left out, and the other doses stay`() {
        val doses = listOf(Dose("Syrup", 1.0, "TSP"), Dose("Paracetamol", 120.0, "MG"))
        val rows = rows(event(Medicine(doses)))
        assertEquals(1, rows.entries.size)
        assertEquals(mapOf("medicine measured in TSP" to 1), rows.leftOut)
    }

    @Test
    fun `a dose of nothing is left out`() {
        val rows = rows(event(Medicine(listOf(Dose("Paracetamol", 0.0, "ML")))))
        assertEquals(mapOf("medicine with a dose of 0" to 1), rows.leftOut)
    }

    @Test
    fun `a temperature keeps its tenth of a degree`() {
        assertEquals("37.8 °C", entries(event(Temperature(37.8))).single().detail)
        assertEquals("38.0 °C", entries(event(Temperature(37.96))).single().detail)
    }

    @Test
    fun `a temperature no thermometer would show is left out`() {
        val reason = mapOf("temperature outside 34 to 43 °C" to 2)
        assertEquals(reason, rows(event(Temperature(33.9)), event(Temperature(43.1), id = "row-2")).leftOut)
        assertEquals(2, rows(event(Temperature(34.0)), event(Temperature(43.0), id = "row-2")).entries.size)
    }

    @Test
    fun `the smallest and largest measurements the form takes are kept`() {
        val least = entries(event(Growth(0.3, 20.0, 15.0))).single() as Entry.Growth
        assertEquals(Triple(300, 200, 150), Triple(least.grams, least.lengthMm, least.headMm))
        val most = entries(event(Growth(40.0, 130.0, 60.0))).single() as Entry.Growth
        assertEquals(Triple(40_000, 1_300, 600), Triple(most.grams, most.lengthMm, most.headMm))
    }

    @Test
    fun `measurements taken together stay one growth entry, to the gram and the millimetre`() {
        val growth = entries(event(Growth(5.24, 58.0, 38.5))).single() as Entry.Growth
        assertEquals(Triple(5240, 580, 385), Triple(growth.grams, growth.lengthMm, growth.headMm))
        assertEquals(shownNoon, growth.at)
        assertEquals(ANOTHER_APP, growth.by)
        val rounded = entries(event(Growth(5.2396, 57.96, null))).single() as Entry.Growth
        assertEquals(Triple(5240, 580, null), Triple(rounded.grams, rounded.lengthMm, rounded.headMm))
    }

    @Test
    fun `a measurement the form would refuse is left out, the others stay`() {
        val slips = rows(event(Growth(5240.0, 58.0, 38.5)), event(Growth(null, 19.9, 60.1), id = "row-2"))
        val reasons =
            mapOf(
                "weight outside 0.3 kg to 40.0 kg" to 1,
                "length outside 20.0 cm to 130.0 cm" to 1,
                "head size outside 15.0 cm to 60.0 cm" to 1,
            )
        assertEquals(reasons, slips.leftOut)
        val kept = slips.entries.single().toEntry(me, athens) as Entry.Growth
        assertEquals(Triple(null, 580, 385), Triple(kept.grams, kept.lengthMm, kept.headMm))
    }

    @Test
    fun `each vaccine is its own entry`() {
        val vaccines = entries(event(Vaccine(listOf("MMR", "MenB"))))
        assertEquals(listOf("MMR", "MenB"), vaccines.map { it.detail })
    }

    @Test
    fun `a nappy keeps its kind, and a blowout goes in the note`() {
        val nappy = Nappy(NappyKind.BOTH, blowout = true, colour = null, texture = null)
        val plain = Nappy(NappyKind.DRY, blowout = false, colour = null, texture = null)
        val shown =
            entries(event(nappy, note = "New size"), event(nappy, id = "row-2"), event(plain, id = "row-3"))
                .map { it as Entry.Nappy }
        assertEquals(listOf(LoggedNappyKind.BOTH, LoggedNappyKind.BOTH, LoggedNappyKind.DRY), shown.map { it.kind })
        assertEquals(listOf("Blowout. New size", "Blowout", ""), shown.map { it.note })
        assertEquals(false, shown.first().rash)
    }

    @Test
    fun `solids are one entry naming every food, with no amount, and the meal kept`() {
        val lunch = event(Solids(listOf("Carrot", "Oats"), Meal.LUNCH))
        val solids = entries(lunch).single() as Entry.Solids
        assertEquals("Carrot, Oats", solids.detail)
        assertEquals(shownNoon, solids.at)
        assertEquals(null to null, solids.grams to solids.size)
        val kept = Json.parseToJsonElement(rows(lunch).entries.single().details).jsonObject["imported"]
        assertEquals(Json.parseToJsonElement("""{"meal":"lunch"}"""), kept)
    }

    @Test
    fun `solids without a food say so`() {
        val solids = entries(event(Solids(emptyList(), null))).single()
        assertEquals("food not recorded", solids.detail)
    }

    @Test
    fun `a dirty nappy's texture and colour are the app's words for the file's`() {
        val known = mapOf("RUN" to "runny", "MUSH" to "mushy", "SOLID" to "firm")
        val textures = known + mapOf("PEBBLE" to "pebbly", "MUCOUS" to "slimy")
        textures.forEach { (word, shown) -> assertEquals(shown, looked(texture = word).texture?.label) }
        val colours = listOf("YELLOW", "BROWN", "GREEN", "BLACK", "RED").associateWith { it.lowercase() }
        val pale = listOf("GREY", "Gray").associateWith { "pale or grey" }
        (colours + pale).forEach { (word, shown) ->
            assertEquals(shown, looked(colour = word).colour?.label)
        }
    }

    @Test
    fun `of several textures or colours the first known one shows, and the file's words are kept`() {
        val nappy = Nappy(NappyKind.DIRTY, blowout = false, colour = "PINK\nGREEN\nBROWN", texture = "ODD")
        val shown = entries(event(nappy)).single() as Entry.Nappy
        assertEquals(null to "green", shown.texture?.label to shown.colour?.label)
        val kept = Json.parseToJsonElement(rows(event(nappy)).entries.single().details).jsonObject["imported"]
        assertEquals(Json.parseToJsonElement("""{"colour":"PINK\nGREEN\nBROWN","texture":"ODD"}"""), kept)
    }

    @Test
    fun `a nappy that is not dirty shows no texture or colour`() {
        val wet = looked("RUN", "GREEN", NappyKind.WET)
        assertEquals(null to null, wet.texture to wet.colour)
    }

    private fun looked(
        texture: String? = null,
        colour: String? = null,
        kind: NappyKind = NappyKind.DIRTY,
    ) = entries(event(Nappy(kind, blowout = false, colour, texture))).single() as Entry.Nappy

    @Test
    fun `what a kind cannot show is kept in the record`() {
        val row = rows(event(Vaccine(listOf("MMR")), note = "Left leg", photo = "leg.jpg")).entries.single()
        val kept = Json.parseToJsonElement(row.details).jsonObject["imported"]
        assertEquals(Json.parseToJsonElement("""{"note":"Left leg","photo":"leg.jpg"}"""), kept)
    }

    @Test
    fun `a record with nothing more to keep carries nothing more`() {
        val row = rows(event(Vaccine(listOf("MMR")))).entries.single()
        assertEquals(Json.parseToJsonElement("""{"name":"MMR"}"""), Json.parseToJsonElement(row.details))
    }

    @Test
    fun `the moment and time zone are the file's, even on the night the clocks go back`() {
        // 01:30 UTC is the second 03:30 of that night in Athens.
        val second = Instant.parse("2026-10-25T01:30:00Z")
        val row = rows(event(Vaccine(listOf("MMR"))).copy(occurredAt = second)).entries.single()
        assertEquals(second, Instant.parse(row.occurredAt))
        assertEquals("Europe/Athens", row.timeZone)
    }

    @Test
    fun `C5 everything lands in the signed-in parent's family and baby, by them, under the import`() {
        val all = result(event(Vaccine(listOf("MMR"))), memories = listOf(memory())).toRows(me, "import-1", null)
        val owners =
            all.entries.map { listOf(it.familyId, it.childId, it.authorId, it.importId) } +
                all.memories.map { listOf(it.familyId, it.childId, it.authorId, it.importId) }
        assertEquals(List(2) { listOf("family-1", "child-1", "user-me", "import-1") }, owners)
    }

    @Test
    fun `C5 ids in the file never choose the family`() {
        val header = "Type,Start Date/time (Epoch),Time Zone,Created By Caregiver,_activityKey,_familyKey,_profileKey"
        val vaccine = "Vaccine,1797538380000,Europe/Athens,Sam,k1,family-other,child-other"
        val file = "$header,[Vaccine] Vaccine\n$vaccine,MMR"
        val row = readNaraExport(file).toRows(me, "import-1", null).entries.single()
        assertEquals("family-1" to "child-1", row.familyId to row.childId)
        assertTrue("other" !in row.toString())
    }

    @Test
    fun `the same row gets the same id each time, and another one in another family`() {
        val feed = event(Breastfeed(Side.LEFT, null, 60, 60))
        val once = rows(feed).entries.map { it.id }
        assertEquals(once, rows(feed).entries.map { it.id })
        assertEquals(2, once.toSet().size)
        assertNotEquals(once, rows(feed, context = Context("family-2")).entries.map { it.id })
        assertNotEquals(once, rows(feed.copy(sourceId = "row-2")).entries.map { it.id })
    }

    @Test
    fun `rows without an identifier are left out, as they could not be recognised again`() {
        val file = result(event(Vaccine(listOf("MMR")), id = ""), memories = listOf(memory(id = "")))
        val rows = file.toRows(me, "i", null)
        assertEquals(0, rows.entries.size + rows.memories.size)
        assertEquals(mapOf("no identifier in the file" to 2), rows.leftOut)
    }

    @Test
    fun `a row listed twice is one record`() {
        val vaccine = event(Vaccine(listOf("MMR")))
        assertEquals(1, rows(vaccine, vaccine).entries.size)
    }

    @Test
    fun `a memory keeps its title, date, note and photo name`() {
        val file = result(memories = listOf(memory(note = "At home", photo = "smile.jpg")))
        val row = file.toRows(me, "i", null).memories.single()
        val shown = row.toMemory(me)!!
        assertEquals("First smile", shown.title)
        assertEquals(LocalDate.of(2026, 11, 20), shown.date)
        assertEquals("At home", shown.note)
        assertEquals(ANOTHER_APP, shown.by)
        assertEquals("""["smile.jpg"]""", row.photoNames)
    }

    @Test
    fun `a memory without a photo names none`() {
        assertEquals(
            null,
            result(memories = listOf(memory()))
                .toRows(me, "i", null)
                .memories
                .single()
                .photoNames,
        )
    }

    @Test
    fun `a memory longer than the server takes is left out instead of cut short`() {
        val fits = listOf(memory(title = "x".repeat(200)), memory(id = "m-2", note = "x".repeat(10_000)))
        assertEquals(2, result(memories = fits).toRows(me, "i", null).memories.size)
        val long = listOf(memory(title = "x".repeat(201)), memory(id = "m-2", note = "x".repeat(10_001)))
        assertEquals(mapOf("memory too long" to 2), result(memories = long).toRows(me, "i", null).leftOut)
    }

    @Test
    fun `kinds not brought in yet and unreadable rows are counted by reason`() {
        val aside = listOf("Sleep", "Sleep").mapIndexed { i, type -> SetAsideRow("s$i", type, emptyMap()) }
        val skipped = listOf(SkippedRow("x", "unreadable time"))
        val leftOut = result(setAside = aside, skipped = skipped).toRows(me, "i", null).leftOut
        assertEquals(mapOf("sleep, not brought in yet" to 2, "unreadable time" to 1), leftOut)
    }
}
