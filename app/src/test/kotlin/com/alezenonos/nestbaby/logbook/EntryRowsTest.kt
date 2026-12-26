package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

// Expected values come from the design's table (docs/superpowers/specs/2026-12-18-logging-database-design.md)
// and from clock arithmetic done by hand, not from running the converter.
class EntryRowsTest {
    private val nicosia = ZoneId.of("Asia/Nicosia")
    private val london = ZoneId.of("Europe/London")
    private val twoPm = LocalDateTime.of(2026, 12, 18, 14, 0)

    private val me =
        object : LogContext {
            override val authorId = "user-me"
            override val familyId = "family-1"
            override val childId = "child-1"

            override fun nameOf(userId: String) = if (userId == "user-sam") "Sam" else "Someone"
        }

    private fun assertDetails(
        json: String,
        row: EntryRow,
    ) = assertEquals(Json.parseToJsonElement(json), Json.parseToJsonElement(row.details))

    private fun row(
        type: String,
        details: String,
        author: String = "user-me",
    ) = EntryRow(
        id = "e1",
        familyId = "family-1",
        childId = "child-1",
        type = type,
        occurredAt = "2026-12-18T12:00:00Z",
        timeZone = "Asia/Nicosia",
        details = details,
        authorId = author,
    )

    @Test
    fun `a row carries the family, child, author, moment and time zone`() {
        val row = Entry.Temperature(twoPm, YOU, 379, id = "e9").toRow(me, nicosia)
        assertEquals("e9", row.id)
        assertEquals("family-1", row.familyId)
        assertEquals("child-1", row.childId)
        assertEquals("user-me", row.authorId)
        assertEquals("2026-12-18T12:00:00Z", row.occurredAt)
        assertEquals("Asia/Nicosia", row.timeZone)
    }

    @Test
    fun `a bottle is saved as in the design`() {
        val row = Entry.Bottle(twoPm, YOU, 120, Milk.FORMULA).toRow(me, nicosia)
        assertEquals("bottle", row.type)
        assertDetails("""{"ml":120,"milk":"formula"}""", row)
        val noted = Entry.Bottle(twoPm, YOU, 90, Milk.EXPRESSED, note = "sleepy").toRow(me, nicosia)
        assertDetails("""{"ml":90,"milk":"expressed","note":"sleepy"}""", noted)
        val cow = Entry.Bottle(twoPm, YOU, 90, Milk.COW).toRow(me, nicosia)
        assertDetails("""{"ml":90,"milk":"cow"}""", cow)
        val goat = Entry.Bottle(twoPm, YOU, 120, Milk.FORMULA, brand = "Kendamil", variation = "Goat")
        val branded = goat.toRow(me, nicosia)
        assertDetails("""{"ml":120,"milk":"formula","brand":"Kendamil","variation":"Goat"}""", branded)
    }

    @Test
    fun `a bottle saved before brands existed reads with none`() {
        val old = row("bottle", """{"ml":120,"milk":"formula"}""").toEntry(me, nicosia) as Entry.Bottle
        assertEquals("", old.brand)
        assertEquals("", old.variation)
        val branded = row("bottle", """{"ml":120,"milk":"formula","brand":"Nactalia","variation":"Gold"}""")
        val back = branded.toEntry(me, nicosia) as Entry.Bottle
        assertEquals("Nactalia", back.brand)
        assertEquals("Gold", back.variation)
    }

    @Test
    fun `a breastfeed, solids and nappy are saved as in the design`() {
        val feed = Entry.Breastfeed(twoPm, YOU, Side.LEFT, 12).toRow(me, nicosia)
        assertEquals("breastfeed", feed.type)
        assertDetails("""{"side":"left","minutes":12}""", feed)
        val solids = Entry.Solids(twoPm, YOU, "Banana", 20).toRow(me, nicosia)
        assertEquals("solids", solids.type)
        assertDetails("""{"food":"Banana","grams":20}""", solids)
        val nappy = Entry.Nappy(twoPm, YOU, NappyKind.WET, rash = false).toRow(me, nicosia)
        assertEquals("nappy", nappy.type)
        assertDetails("""{"kind":"wet","rash":false}""", nappy)
        val both = Entry.Nappy(twoPm, YOU, NappyKind.BOTH, rash = true, note = "red").toRow(me, nicosia)
        assertDetails("""{"kind":"both","rash":true,"note":"red"}""", both)
    }

    @Test
    fun `solids save a size and grams only when given`() {
        assertDetails("""{"food":"Banana"}""", Entry.Solids(twoPm, YOU, "Banana").toRow(me, nicosia))
        val sizes =
            mapOf(
                "taste" to Portion.TASTE,
                "little" to Portion.LITTLE,
                "half" to Portion.HALF,
                "all" to Portion.ALL,
            )
        sizes.forEach { (word, size) ->
            val row = Entry.Solids(twoPm, YOU, "Banana", size = size).toRow(me, nicosia)
            assertDetails("""{"food":"Banana","size":"$word"}""", row)
        }
    }

    // Approved plan, 2026-12-25: how each food went down. A reaction may have no words, and that is still a reaction.
    @Test
    fun `solids save how each food went down only when marked`() {
        val marks =
            listOf(
                FoodMark("Egg", Taste.LOVED, "Red cheeks"),
                FoodMark("Pear", Taste.NOT_KEEN),
                FoodMark("Yogurt", Taste.OK),
                FoodMark("Oats", reaction = ""),
            )
        val row = Entry.Solids(twoPm, YOU, "Egg, Pear, Yogurt, Oats", marks = marks).toRow(me, nicosia)
        assertDetails(
            """{"food":"Egg, Pear, Yogurt, Oats","marks":[{"food":"Egg","taste":"loved","reaction":"Red cheeks"},
            {"food":"Pear","taste":"not_keen"},{"food":"Yogurt","taste":"ok"},{"food":"Oats","reaction":""}]}""",
            row,
        )
        assertEquals(marks, (row.toEntry(me, nicosia) as Entry.Solids).marks)
        val unmarked = row("solids", """{"food":"Egg"}""").toEntry(me, nicosia) as Entry.Solids
        assertEquals(emptyList<FoodMark>(), unmarked.marks)
    }

    @Test
    fun `solids saved before sizes keep their grams, and a food alone is enough`() {
        val old = row("solids", """{"food":"Banana","grams":20}""").toEntry(me, nicosia) as Entry.Solids
        assertEquals(20, old.grams)
        assertNull(old.size)
        val bare = row("solids", """{"food":"Banana"}""").toEntry(me, nicosia) as Entry.Solids
        assertNull(bare.grams)
        assertEquals("Banana", bare.detail)
    }

    @Test
    fun `a nappy saves texture and colour only when given`() {
        val nappy = Entry.Nappy(twoPm, YOU, NappyKind.DIRTY, rash = false)
        assertDetails("""{"kind":"dirty","rash":false}""", nappy.toRow(me, nicosia))
        val described = nappy.copy(texture = Texture.RUNNY, colour = Colour.GREY).toRow(me, nicosia)
        assertDetails("""{"kind":"dirty","rash":false,"texture":"runny","colour":"grey"}""", described)
    }

    @Test
    fun `a breastfeed being timed is saved with no minutes and no end`() {
        val row = Entry.Breastfeed(twoPm, YOU, Side.LEFT, null).toRow(me, nicosia)
        assertDetails("""{"side":"left"}""", row)
        assertNull(row.endedAt)
        val back = row.toEntry(me, nicosia) as Entry.Breastfeed
        assertNull(back.minutes)
        assertTrue(back.running)
    }

    @Test
    fun `a timed breastfeed keeps its end as one moment in UTC`() {
        val stopped = Entry.Breastfeed(twoPm, YOU, Side.LEFT, 13, ended = twoPm.plusSeconds(754))
        val row = stopped.toRow(me, nicosia)
        assertEquals("2026-12-18T12:12:34Z", row.endedAt)
        assertEquals(stopped, row.toEntry(me, nicosia))
        assertEquals(twoPm.minusHours(2).plusSeconds(754), (row.toEntry(me, london) as Entry.Breastfeed).ended)
    }

    @Test
    fun `an end on any other kind of entry, or one that cannot be read, is left out`() {
        assertNull(Entry.Bottle(twoPm, YOU, 120, Milk.FORMULA).toRow(me, nicosia).endedAt)
        val unreadable = row("breastfeed", """{"side":"left","minutes":5}""").copy(endedAt = "soon")
        assertNull((unreadable.toEntry(me, nicosia) as Entry.Breastfeed).ended)
    }

    @Test
    fun `a growth entry is saved with only what was measured`() {
        val row = Entry.Growth(twoPm, YOU, grams = 5240, headMm = 385).toRow(me, nicosia)
        assertEquals("growth", row.type)
        assertDetails("""{"grams":5240,"head_mm":385}""", row)
        val all = Entry.Growth(twoPm, YOU, grams = 5240, lengthMm = 580, headMm = 385, id = "e1")
        assertDetails("""{"grams":5240,"length_mm":580,"head_mm":385}""", all.toRow(me, nicosia))
        assertEquals(all, all.toRow(me, nicosia).toEntry(me, nicosia))
    }

    @Test
    fun `a growth entry with nothing measured cannot be read`() {
        assertNull(row("growth", "{}").toEntry(me, nicosia))
        assertNull(row("growth", """{"grams":"heavy"}""").toEntry(me, nicosia))
    }

    @Test
    fun `a medicine keeps the dose exactly as typed`() {
        val row = Entry.Medicine(twoPm, YOU, "Calpol", "2.5", DoseUnit.ML).toRow(me, nicosia)
        assertEquals("medicine", row.type)
        assertDetails("""{"name":"Calpol","amount":"2.5","unit":"ml"}""", row)
        val back = row.toEntry(me, nicosia)!!
        assertEquals("Medicine · Calpol", back.title)
        assertEquals("2.5 ml", back.detail)
    }

    @Test
    fun `a temperature and a vaccine are saved as in the design`() {
        val temp = Entry.Temperature(twoPm, YOU, 379).toRow(me, nicosia)
        assertEquals("temperature", temp.type)
        assertDetails("""{"tenths":379}""", temp)
        val vaccine = Entry.Vaccine(twoPm, YOU, "MMR").toRow(me, nicosia)
        assertEquals("vaccine", vaccine.type)
        assertDetails("""{"name":"MMR"}""", vaccine)
    }

    // Health profile design: guests read the log, so a cream says only its name, never what it is for.
    @Test
    fun `a cream is saved by its name only`() {
        val cream = Entry.Cream(twoPm, YOU, "Barrier cream").toRow(me, nicosia)
        assertEquals("cream", cream.type)
        assertDetails("""{"name":"Barrier cream"}""", cream)
    }

    @Test
    fun `every kind comes back as it was saved`() {
        val entries =
            listOf(
                Entry.Bottle(twoPm, YOU, 120, Milk.FORMULA, note = "sleepy"),
                Entry.Bottle(twoPm, YOU, 120, Milk.GOAT),
                Entry.Bottle(twoPm, YOU, 120, Milk.OAT),
                Entry.Bottle(twoPm, YOU, 150, Milk.FORMULA, brand = "Frezylac", variation = "Platinum"),
                Entry.Breastfeed(twoPm, YOU, Side.RIGHT, 7),
                Entry.Solids(twoPm, YOU, "Avocado", 35),
                Entry.Solids(twoPm, YOU, "Avocado"),
                Entry.Solids(twoPm, YOU, "Avocado", 35, size = Portion.LITTLE),
                Entry.Nappy(twoPm, YOU, NappyKind.DIRTY, rash = true),
                Entry.Nappy(twoPm, YOU, NappyKind.BOTH, rash = false, texture = Texture.SLIMY, colour = Colour.BLACK),
                Entry.Nappy(twoPm, YOU, NappyKind.WET, rash = false),
                Entry.Medicine(twoPm, YOU, "Nurofen", "0.75", DoseUnit.DROPS),
                Entry.Temperature(twoPm, YOU, 412),
                Entry.Vaccine(twoPm, YOU, "6-in-1"),
                Entry.Cream(twoPm, YOU, "Barrier cream"),
            )
        entries.forEach { assertEquals(it, it.toRow(me, nicosia).toEntry(me, nicosia)) }
    }

    @Test
    fun `a time is shown on the clock of the phone reading it`() {
        // 12:00 UTC on 18 December: 14:00 in Nicosia (UTC+2), 12:00 in London (UTC+0).
        val row = row("vaccine", """{"name":"MMR"}""")
        assertEquals(LocalDateTime.of(2026, 12, 18, 14, 0), row.toEntry(me, nicosia)!!.at)
        assertEquals(LocalDateTime.of(2026, 12, 18, 12, 0), row.toEntry(me, london)!!.at)
    }

    @Test
    fun `a moment written with a space instead of T is read`() {
        // Postgres writes timestamps as text with a space; the sync service may pass them on that way.
        val row = row("vaccine", """{"name":"MMR"}""").copy(occurredAt = "2026-12-18 12:00:00.123+00")
        assertEquals(LocalDateTime.of(2026, 12, 18, 14, 0, 0, 123_000_000), row.toEntry(me, nicosia)!!.at)
    }

    @Test
    fun `summer time is followed`() {
        // 12:00 UTC on 1 July: London is on summer time (UTC+1), so 13:00.
        val row = row("vaccine", """{"name":"MMR"}""").copy(occurredAt = "2026-07-01T12:00:00Z")
        assertEquals(LocalDateTime.of(2026, 7, 1, 13, 0), row.toEntry(me, london)!!.at)
    }

    @Test
    fun `own entries say You and the other parent's show their name`() {
        assertEquals(YOU, row("vaccine", """{"name":"MMR"}""").toEntry(me, nicosia)!!.by)
        assertEquals("Sam", row("vaccine", """{"name":"MMR"}""", author = "user-sam").toEntry(me, nicosia)!!.by)
        assertEquals("Someone", row("vaccine", """{"name":"MMR"}""", author = "user-x").toEntry(me, nicosia)!!.by)
    }

    @Test
    fun `last changed is shown only once the server records a later change`() {
        val base = row("vaccine", """{"name":"MMR"}""", author = "user-sam")
        val created = "2026-12-18T12:00:01Z"
        val later = "2026-12-18T12:30:00Z"

        fun changer(
            by: String?,
            updated: String,
        ) = base.copy(updatedBy = by, createdAt = created, updatedAt = updated).toEntry(me, nicosia)!!.changedBy
        assertNull(base.toEntry(me, nicosia)!!.changedBy)
        assertNull(changer("user-me", created))
        assertNull(changer(null, later))
        assertEquals(YOU, changer("user-me", later))
        assertEquals("Sam", changer("user-sam", later))
    }

    @Test
    fun `unreadable rows are skipped`() {
        assertNull(row("nap", "{}").toEntry(me, nicosia))
        assertNull(row("medicine", "{}").toEntry(me, nicosia))
        assertNull(row("medicine", "not json").toEntry(me, nicosia))
        assertNull(row("bottle", """{"ml":"lots","milk":"formula"}""").toEntry(me, nicosia))
        assertNull(row("bottle", """{"ml":120,"milk":"camel"}""").toEntry(me, nicosia))
        assertNull(row("bottle", """{"ml":120,"milk":"formula","brand":7}""").toEntry(me, nicosia))
        assertNull(row("vaccine", """{"name":5}""").toEntry(me, nicosia))
        assertNull(row("vaccine", """{"name":"MMR"}""").copy(occurredAt = "yesterday").toEntry(me, nicosia))
    }
}
