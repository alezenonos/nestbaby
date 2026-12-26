package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.importing.parseCsv
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.HealthRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.Sex
import com.alezenonos.nestbaby.photos.Photo
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream

/** What a parent finds in the file, as the export design's sample shows it. Every record here is made up. */
class FamilyCopyTest {
    private object Me : LogContext {
        override val authorId = "user-me"
        override val familyId = "family-1"
        override val childId = "child-1"

        override fun nameOf(userId: String) = mapOf("user-me" to "Alex", "user-sam" to "Sam")[userId] ?: "Someone"
    }

    private val mia = CopiedBaby("Mia", LocalDate.of(2026, 10, 16), Sex.GIRL)

    private fun entry(
        type: String,
        details: String,
        author: String = "user-me",
        importId: String? = null,
        endedAt: String? = null,
    ) = EntryRow(
        id = "e-1",
        familyId = "family-1",
        childId = "child-1",
        type = type,
        occurredAt = "2026-12-19 04:40:00+00",
        timeZone = "Europe/Athens",
        details = details,
        authorId = author,
        endedAt = endedAt,
        importId = importId,
    )

    private fun memory(
        title: String = "First smile",
        note: String? = "At the window",
        photos: String? = null,
    ) = MemoryRow("m-1", "family-1", "child-1", title, "2026-12-18", note, "user-sam", photoNames = photos)

    private fun files(
        copy: FamilyCopy,
        included: List<String> = emptyList(),
    ): Map<String, String> {
        val bytes =
            ByteArrayOutputStream()
                .also { runBlocking { copy.writeTo(it, included) { id -> "picture $id".toByteArray() } } }
                .toByteArray()
        return ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes().toString(Charsets.UTF_8) }
        }
    }

    private fun copy(
        entries: List<EntryRow> = emptyList(),
        memories: List<MemoryRow> = emptyList(),
        baby: CopiedBaby = mia,
        health: List<HealthRow> = emptyList(),
    ) = files(FamilyCopy(Me, baby, LogRows(entries, memories, health), LocalDate.of(2026, 12, 19)))

    private fun table(csv: String): List<Map<String, String>> {
        val rows = parseCsv(csv)
        return rows.drop(1).map { rows.first().zip(it).toMap() }
    }

    private fun shown(row: EntryRow): List<String?> {
        val line = table(copy(listOf(row)).getValue("entries.csv")).single()
        return listOf("Kind", "Detail", "Amount", "Note").map(line::get)
    }

    @Test
    fun `the file holds the entries, the memories, the health profile and a note on what they mean`() {
        assertEquals(setOf("entries.csv", "memories.csv", "health.csv", "read-me.txt"), copy().keys)
        assertEquals("nestbaby-copy-2026-12-19.zip", copyFileName(LocalDate.of(2026, 12, 19)))
    }

    @Test
    fun `an entry says when it happened where it was logged, who logged it and about whom`() {
        val sams = entry("vaccine", """{"name":"MMR"}""", author = "user-sam")
        val line = table(copy(listOf(sams)).getValue("entries.csv")).single()
        assertEquals("2026-12-19" to "06:40", line["Date"] to line["Time"])
        assertEquals(listOf("Europe/Athens", "Sam", "Mia"), listOf("Time zone", "Logged by", "Baby").map(line::get))
        val mine = table(copy(listOf(entry("vaccine", """{"name":"MMR"}"""))).getValue("entries.csv")).single()
        assertEquals("Alex", mine["Logged by"], "a file is read by others too, so it never says You")
    }

    @Test
    fun `each kind reads as it does in the app`() {
        val rows =
            listOf(
                entry("bottle", """{"ml":120,"milk":"formula","note":"Sleepy","brand":"Brand A","variation":"1"}""") to
                    listOf("Bottle", "Formula · Brand A 1", "120 ml", "Sleepy"),
                entry("bottle", """{"ml":0,"milk":"expressed"}""") to listOf("Bottle", "Expressed milk", "", ""),
                entry("breastfeed", """{"side":"left","minutes":12}""") to listOf("Breastfeed", "Left", "12 min", ""),
                entry("breastfeed", """{"side":"right","minutes":0}""") to listOf("Breastfeed", "Right", "", ""),
                entry("breastfeed", """{"side":"right","minutes":0}""", endedAt = "2026-12-19T04:40:09Z") to
                    listOf("Breastfeed", "Right", "0 min", ""),
                entry("breastfeed", """{"side":"right"}""") to listOf("Breastfeed", "Right", "in progress", ""),
                entry("solids", """{"food":"oats","size":"half","grams":40}""") to
                    listOf("Solids", "oats", "about half, 40 g", ""),
                entry(
                    "solids",
                    """{"food":"Egg, Pear","marks":[{"food":"Egg","reaction":"Red cheeks"},{"food":"Pear","taste":"ok"}],
                    "imported":{"note":"At lunch"}}""",
                ) to
                    listOf("Solids", "Egg, Pear", "", "Egg: Had a reaction: Red cheeks. Pear: OK. At lunch"),
                entry("nappy", """{"kind":"both","rash":true,"note":"Blowout","texture":"runny","colour":"green"}""") to
                    listOf("Nappy", "Wet and dirty · Runny, green · Rash", "", "Blowout"),
                entry("medicine", """{"name":"Paracetamol","amount":"2.5","unit":"ml"}""") to
                    listOf("Medicine", "Paracetamol", "2.5 ml", ""),
                entry("medicine", """{"name":"Vitamin D","amount":"","unit":"ml"}""") to
                    listOf("Medicine", "Vitamin D", "", ""),
                entry("temperature", """{"tenths":378}""") to listOf("Temperature", "", "37.8 °C", ""),
                entry("vaccine", """{"name":"MMR","imported":{"note":"Left leg"}}""") to
                    listOf("Vaccine", "MMR", "", "Left leg"),
                entry("growth", """{"grams":5240,"head_mm":390}""") to
                    listOf("Growth", "", "5.24 kg · head 39.0 cm", ""),
            )
        rows.forEach { (row, expected) -> assertEquals(expected, shown(row), row.details) }
    }

    @Test
    fun `a record this version cannot read is still in the file`() {
        val line = table(copy(listOf(entry("sleep", """{"hours":2}"""))).getValue("entries.csv")).single()
        assertEquals(listOf("Sleep", "", """{"hours":2}"""), listOf("Kind", "Detail", "Data").map(line::get))
        val nowhere = entry("vaccine", "{}").copy(occurredAt = "?", timeZone = "?")
        val broken = table(copy(listOf(nowhere)).getValue("entries.csv")).single()
        assertEquals(listOf("", "", "?"), listOf("Date", "Time", "Moment").map(broken::get))
    }

    @Test
    fun `a record from another app does not get the name of the parent who brought it in`() {
        val row = entry("vaccine", """{"name":"MMR"}""", importId = "i-1")
        assertEquals("Another app", table(copy(listOf(row)).getValue("entries.csv")).single()["Logged by"])
        val brought = memory().copy(importId = "i-1")
        val written = table(copy(memories = listOf(brought)).getValue("memories.csv")).single()
        assertEquals("Another app", written["Written by"])
    }

    @Test
    fun `a memory has its date, words, writer and the names of its photos`() {
        val memory = memory(photos = """["a.jpg","b.jpg"]""")
        val line = table(copy(memories = listOf(memory)).getValue("memories.csv")).single()
        val shown = listOf("Date", "Title", "Note", "Written by", "Photos", "Baby").map(line::get)
        assertEquals(listOf("2026-12-18", "First smile", "At the window", "Sam", "a.jpg, b.jpg", "Mia"), shown)
    }

    // Design (2026-12-22-save-a-copy-design.md): a photo's file is named in its memory, so it finds its way back.
    @Test
    fun `photos are in a folder of their own, under the names their memory gives them`() {
        val memory = memory(photos = """["a.jpg","never-added.jpg"]""")
        val photos = mapOf("m-1" to listOf(Photo("p1", "m-1", sourceName = "a.jpg"), Photo("p2", "m-1")))
        val copy = FamilyCopy(Me, mia, LogRows(emptyList(), listOf(memory)), LocalDate.of(2026, 12, 19), photos)
        assertEquals(listOf("p1", "p2"), copy.photoIds)
        val files = files(copy, included = listOf("p1", "p2"))
        assertEquals("picture p1", files["photos/2026-12-18-p1.jpg"])
        assertEquals("picture p2", files["photos/2026-12-18-p2.jpg"])
        val line = table(files.getValue("memories.csv")).single()
        assertEquals("2026-12-18-p1.jpg, never-added.jpg, 2026-12-18-p2.jpg", line["Photos"])
        assertTrue("photos" in files.getValue("read-me.txt"))
    }

    /** The size said before saving is that of the pictures: these are compressed already. */
    @Test
    fun `pictures go in as they are`() {
        val photos = mapOf("m-1" to listOf(Photo("p1", "m-1")))
        val copy = FamilyCopy(Me, mia, LogRows(emptyList(), listOf(memory())), LocalDate.of(2026, 12, 19), photos)
        val zip = ByteArrayOutputStream()
        runBlocking { copy.writeTo(zip, listOf("p1")) { ByteArray(100_000) } }
        assertTrue(zip.size() > 100_000)
    }

    @Test
    fun `a photo that could not be fetched is still named, but has no file`() {
        val photos = mapOf("m-1" to listOf(Photo("p1", "m-1"), Photo("p2", "m-1")))
        val copy = FamilyCopy(Me, mia, LogRows(emptyList(), listOf(memory())), LocalDate.of(2026, 12, 19), photos)
        val files = files(copy, included = listOf("p2"))
        assertEquals(listOf("photos/2026-12-18-p2.jpg"), files.keys.filter { it.startsWith("photos/") })
        val line = table(files.getValue("memories.csv")).single()
        assertEquals("2026-12-18-p1.jpg, 2026-12-18-p2.jpg", line["Photos"])
    }

    @Test
    fun `photos of a memory that is not in the copy are left out`() {
        val photos = mapOf("gone" to listOf(Photo("p1", "gone")))
        val copy = FamilyCopy(Me, mia, LogRows(emptyList(), listOf(memory())), LocalDate.of(2026, 12, 19), photos)
        assertEquals(emptyList<String>(), copy.photoIds)
    }

    @Test
    fun `a cream in the copy says which`() {
        val cream = entry("cream", """{"name":"Barrier cream"}""")
        val line = table(copy(entries = listOf(cream)).getValue("entries.csv")).single()
        assertEquals("Barrier cream", line["Detail"])
    }

    // Design (health profile): a copy includes all of it, the past and what guests do not see too.
    @Test
    fun `an allergy and a condition say what they are, what to do and who sees them`() {
        val egg =
            HealthRow("h1", "family-1", "child-1", "allergy", "Egg", "Call us", audience = "everyone", authorId = "x")
        val rash =
            HealthRow(
                id = "h2",
                familyId = "family-1",
                childId = "child-1",
                kind = "condition",
                name = "Nappy rash",
                cream = "Barrier cream",
                creamWhen = "At every change",
                audience = "parents",
                endedOn = "2026-12-10",
                authorId = "x",
            )
        val lines = table(copy(health = listOf(egg, rash)).getValue("health.csv"))
        val columns = listOf("Kind", "Name", "What to do", "Cream", "When", "Guests see it", "Better on", "Baby")
        assertEquals(
            listOf(
                listOf("Allergy", "Egg", "Call us", "", "", "Yes", "", "Mia"),
                listOf("Condition", "Nappy rash", "", "Barrier cream", "At every change", "No", "2026-12-10", "Mia"),
            ),
            lines.map { line -> columns.map(line::get) },
        )
        assertTrue("health.csv" in copy().getValue("read-me.txt"))
        assertEquals(1, FamilyCopy(Me, mia, LogRows(emptyList(), emptyList(), listOf(egg)), LocalDate.MIN).size)
    }

    @Test
    fun `records are in the order they happened, oldest first`() {
        val late = entry("vaccine", """{"name":"late"}""").copy(occurredAt = "2026-12-19T09:00:00Z")
        val early = entry("vaccine", """{"name":"early"}""").copy(occurredAt = "2026-12-19 08:00:00+00")
        assertEquals(
            listOf("early", "late"),
            table(copy(listOf(late, early)).getValue("entries.csv")).map { it["Detail"] },
        )
        val memories = listOf(memory("new"), memory("old").copy(occurredOn = "2026-12-01"))
        assertEquals(
            listOf("old", "new"),
            table(copy(memories = memories).getValue("memories.csv")).map { it["Title"] },
        )
    }

    @Test
    fun `commas, quotes, line breaks and Greek survive, and spreadsheets are told it is UTF-8`() {
        val note = """Said "μαμά", then""" + "\nslept"
        val csv = copy(memories = listOf(memory(note = note))).getValue("memories.csv")
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.endsWith("\r\n"))
        assertEquals(note, table(csv).single()["Note"])
    }

    /** OWASP, CSV injection: a cell a spreadsheet would run as a formula starts with an apostrophe instead. */
    @Test
    fun `nothing anyone typed runs as a formula in a spreadsheet`() {
        listOf("=1+1", "+1", "-1", "@SUM(A1)", "\t=1", "\r=1").forEach { typed ->
            val csv = copy(memories = listOf(memory(title = typed))).getValue("memories.csv")
            assertEquals("'$typed", table(csv).single()["Title"])
        }
        val plain = table(copy(memories = listOf(memory(title = "1=1"))).getValue("memories.csv")).single()
        assertEquals("1=1", plain["Title"])
    }

    @Test
    fun `the note says whose log it is, how to bring it back and that anyone can read it`() {
        val text = copy().getValue("read-me.txt")
        assertTrue("Mia (girl), born 2026-10-16" in text)
        assertTrue("2026-12-19" in text)
        assertTrue("Anyone who has this file can read it" in text)
        assertTrue("Bring in your history" in text)
        val unsaid = copy(baby = mia.copy(sex = null)).getValue("read-me.txt")
        assertTrue("Mia, born 2026-10-16" in unsaid)
        assertFalse("girl" in unsaid)
        assertFalse("due" in unsaid)
        val early = copy(baby = mia.copy(dueDate = LocalDate.of(2026, 11, 20))).getValue("read-me.txt")
        assertTrue("born 2026-10-16 (due 2026-11-20), saved" in early)
    }
}
