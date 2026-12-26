package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.exporting.CopiedBaby
import com.alezenonos.nestbaby.exporting.ENTRIES_FILE
import com.alezenonos.nestbaby.exporting.FamilyCopy
import com.alezenonos.nestbaby.exporting.LogRows
import com.alezenonos.nestbaby.exporting.MEMORIES_FILE
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.HealthRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.changeableBy
import com.alezenonos.nestbaby.logbook.toEntry
import com.alezenonos.nestbaby.photos.Photo
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset.UTC
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Reading a saved copy back (export design, "Bringing a copy back"). Every record here is made up. */
class SavedCopyTest {
    private class Context(
        override val familyId: String,
        override val authorId: String = "user-me",
        override val childId: String = "child-of-$familyId",
        private val names: Map<String, String> = mapOf("user-me" to "Alex"),
    ) : LogContext {
        override fun nameOf(userId: String) = names[userId] ?: "Someone"

        override fun memberNamed(name: String) = names.entries.singleOrNull { it.value == name }?.key
    }

    private val old = Context("family-1")
    private val new = Context("family-2", authorId = "user-new")

    private fun entry(
        type: String,
        details: String,
        id: String = "e-$type",
        endedAt: String? = null,
    ) = EntryRow(
        id = id,
        familyId = "family-1",
        childId = "child-1",
        type = type,
        occurredAt = "2026-12-19 04:40:09.5+00",
        timeZone = "Europe/Athens",
        details = details,
        authorId = "user-me",
        endedAt = endedAt,
    )

    private val every =
        listOf(
            entry("bottle", """{"ml":120,"milk":"formula","note":"=Sleepy, \"very\"","brand":"Brand A"}"""),
            entry("breastfeed", """{"side":"left","minutes":12}""", endedAt = "2026-12-19 04:52:00+00"),
            entry("solids", """{"food":"oats","size":"half"}"""),
            entry("nappy", """{"kind":"wet","rash":false}"""),
            entry("medicine", """{"name":"Paracetamol","amount":"2.5","unit":"ml"}"""),
            entry("temperature", """{"tenths":378}"""),
            entry("vaccine", """{"name":"MMR","imported":{"note":"Left leg","photo":"leg.jpg"}}"""),
            entry("growth", """{"grams":5240,"length_mm":580}"""),
        )

    private val smile =
        MemoryRow("m-1", "family-1", "child-1", "=First, μαμά", "2026-12-18", "A\nB", "user-me")
            .copy(photoNames = """["a.jpg","b.jpg"]""")

    private fun bytes(
        entries: List<EntryRow> = emptyList(),
        memories: List<MemoryRow> = emptyList(),
        health: List<HealthRow> = emptyList(),
    ): ByteArray {
        val baby = CopiedBaby("Mia", LocalDate.of(2026, 10, 16), sex = null)
        val copy = FamilyCopy(old, baby, LogRows(entries, memories, health), LocalDate.of(2026, 12, 19))
        return ByteArrayOutputStream().also { runBlocking { copy.writeTo(it) } }.toByteArray()
    }

    private fun read(
        entries: List<EntryRow> = emptyList(),
        memories: List<MemoryRow> = emptyList(),
        health: List<HealthRow> = emptyList(),
    ) = readImportFile(bytes(entries, memories, health).inputStream())

    private fun ImportFile.into(
        context: LogContext,
        known: Set<String> = emptySet(),
    ) = rows(context, "import-1", unsaidMilk = null, known)

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
            }
        }
        return out.toByteArray()
    }

    // Issue 144: the tables of two babies' copies put together by hand.
    @Test
    fun `a copy that names two babies says so, whichever table names the second`() {
        val file = { text: Map<String, String> -> readImportFile(zip(*text.toList().toTypedArray()).inputStream()) }
        val mia = tables(read = bytes(every, listOf(smile)))
        val other = tables(read = bytes(every, listOf(smile))).mapValues { it.value.replace("Mia", "Leo") }
        assertEquals(1, file(mia).babies)
        assertEquals("Mia", file(mia).baby)
        assertEquals(2, file(mia + (MEMORIES_FILE to other.getValue(MEMORIES_FILE))).babies)
        assertEquals(2, file(other + (MEMORIES_FILE to mia.getValue(MEMORIES_FILE))).babies)
        assertEquals(1, read().babies, "an empty copy")
    }

    private fun tables(read: ByteArray): Map<String, String> =
        ZipInputStream(read.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }
                .filter { it.name in setOf(ENTRIES_FILE, MEMORIES_FILE) }
                .associate { it.name to zip.readBytes().toString(Charsets.UTF_8) }
        }

    @Test
    fun `a memory's festive touch comes back, one this version does not know is left out`() {
        val touches = listOf("christmas", null, "carnival")
        val memories = touches.mapIndexed { i, touch -> smile.copy(id = "m-$i", festive = touch) }
        assertEquals(listOf("christmas", null, null), read(memories = memories).into(new).memories.map { it.festive })
    }

    @Test
    fun `every kind of entry comes back as it was`() {
        val back = read(every).into(new)
        assertEquals(emptyMap<String, Int>(), back.leftOut)
        assertEquals(every.map { it.type to it.toEntry(new, UTC)!!.detail }, back.entries.map { it.shown() })
        assertEquals(every.map { json(it.details) }, back.entries.map { json(it.details).withoutLogger() })
        back.entries.forEach {
            assertEquals("2026-12-19T04:40:09.500Z" to "Europe/Athens", it.occurredAt to it.timeZone)
        }
        assertEquals("2026-12-19T04:52:00Z", back.entries.single { it.type == "breastfeed" }.endedAt)
        assertNull(back.entries.first().endedAt)
    }

    private fun EntryRow.shown() = type to toEntry(new, UTC)!!.detail

    /** Without the name of who logged it, which a record from a copy gains (issue 106, below). */
    private fun JsonObject.withoutLogger(): JsonObject {
        val imported = getValue("imported").jsonObject - "by"
        return JsonObject(if (imported.isEmpty()) this - "imported" else this + ("imported" to JsonObject(imported)))
    }

    private fun json(details: String) = Json.parseToJsonElement(details).jsonObject

    // Issue 106: a restored record said "Another app", though the copy names who logged it. The entry keeps
    // the member's id, never the name: guests get the entry but no names, and a deleted account leaves none.
    @Test
    fun `a record comes back under the name of who logged it, and is copied under it again`() {
        val note = entry("vaccine", """{"name":"MMR","imported":{"note":"Left leg"}}""")
        val back = read(listOf(note)).into(new).entries.single()
        assertEquals("Alex", back.toEntry(new, UTC)!!.by)
        assertEquals(json("""{"note":"Left leg","by":"user-me"}"""), json(back.details)["imported"])
        val again = read(listOf(back.copy(id = "e-again"))).into(old).entries.single()
        assertEquals("Alex", again.toEntry(old, UTC)!!.by)
        val withoutNames = Context("family-2", authorId = "guest", names = emptyMap())
        assertEquals("Someone", back.toEntry(withoutNames, UTC)!!.by)
    }

    @Test
    fun `a record restored where nobody has that name keeps neither the name nor an old id`() {
        val strangers = Context("family-3", names = mapOf("user-kim" to "Kim"))
        val named = entry("vaccine", """{"name":"MMR","imported":{"note":"Left leg","by":"user-me"}}""")
        val back = read(listOf(named)).into(strangers).entries.single()
        assertEquals("Another app", back.toEntry(strangers, UTC)!!.by)
        assertEquals(json("""{"name":"MMR","imported":{"note":"Left leg"}}"""), json(back.details))
        val only = entry("vaccine", """{"name":"MMR","imported":{"by":"user-me"}}""")
        assertEquals(
            json("""{"name":"MMR"}"""),
            json(
                read(listOf(only))
                    .into(strangers)
                    .entries
                    .single()
                    .details,
            ),
        )
    }

    @Test
    fun `a guest's own restored record is not theirs to change, as the server refuses it`() {
        val guest = Context("family-2", authorId = "user-me")
        val back = read(listOf(entry("vaccine", """{"name":"MMR"}"""))).into(new).entries.single()
        assertFalse(back.toEntry(guest, UTC)!!.changeableBy(guest = true))
    }

    @Test
    fun `a feed one parent started and the other switched is still one feed once restored`() {
        val two = Context("family-1", names = mapOf("user-me" to "Alex", "user-sam" to "Sam"))
        val left = entry("breastfeed", """{"side":"left","minutes":12}""", "e-1", "2026-12-19 04:52:09.5+00")
        val right =
            entry("breastfeed", """{"side":"right","minutes":8}""", "e-2", "2026-12-19 05:00:09.5+00")
                .copy(occurredAt = "2026-12-19 04:52:09.5+00", authorId = "user-sam")
        val file = ByteArrayOutputStream()
        val baby = CopiedBaby("Mia", LocalDate.of(2026, 10, 16), sex = null)
        val copy = FamilyCopy(two, baby, LogRows(listOf(left, right), emptyList()), LocalDate.of(2026, 12, 19))
        runBlocking { copy.writeTo(file) }
        val back = readImportFile(file.toByteArray().inputStream()).into(two).entries
        val book = Logbook(back.map { it.toEntry(two, UTC)!! })
        assertEquals(setOf("Alex", "Sam"), book.entries.map { it.by }.toSet())
        assertEquals(1, book.summary(LocalDate.of(2026, 12, 19)).feeds)
    }

    @Test
    fun `a record without a name of its own still says another app`() {
        val brought = entry("vaccine", """{"name":"MMR"}""").copy(importId = "i-1")
        val back = read(listOf(brought)).into(new).entries.single()
        assertEquals("Another app", back.toEntry(new, UTC)!!.by)
        assertEquals("""{"name":"MMR"}""", back.details)
        val header = "Record id,Record type,Moment,Ended,Time zone,Data,Logged by"
        val row = """e-1,vaccine,2026-12-19 04:40:09+00,,Europe/Athens,"{""name"":""MMR""}","""
        listOf("", " ", "You").forEach { name ->
            val file = zip("entries.csv" to "$header\n$row$name", "memories.csv" to "Record id,Data\n")
            val entry = readImportFile(file.inputStream()).into(new).entries.single()
            assertEquals("Another app", entry.toEntry(new, UTC)!!.by, "'$name'")
        }
    }

    @Test
    fun `a memory comes back as it was, photo names too`() {
        val file = read(memories = listOf(smile))
        val back = file.into(new).memories.single()
        assertEquals(listOf(smile.title, smile.occurredOn, smile.note), listOf(back.title, back.occurredOn, back.note))
        assertEquals(smile.photoNames, back.photoNames)
        assertNull(
            read(memories = listOf(smile.copy(photoNames = null)))
                .into(new)
                .memories
                .single()
                .photoNames,
        )
    }

    @Test
    fun `a memory comes back naming its photos as the files in the copy are named`() {
        val baby = CopiedBaby("Mia", LocalDate.of(2026, 10, 16), sex = null)
        val photos = mapOf("m-1" to listOf(Photo("p1", "m-1", sourceName = "a.jpg")))
        val copy = FamilyCopy(old, baby, LogRows(emptyList(), listOf(smile)), LocalDate.of(2026, 12, 19), photos)
        val out = ByteArrayOutputStream()
        runBlocking { copy.writeTo(out, copy.photoIds) { "picture".toByteArray() } }
        val back = readImportFile(out.toByteArray().inputStream()).into(new).memories.single()
        assertEquals("""["2026-12-18-p1.jpg","b.jpg"]""", back.photoNames)
    }

    private val egg =
        HealthRow(
            id = "h-1",
            familyId = "family-1",
            childId = "child-1",
            kind = "allergy",
            name = "=Egg",
            note = "Call us",
            cream = "",
            creamWhen = "",
            audience = "everyone",
            authorId = "user-me",
        )

    private val rash =
        HealthRow(
            id = "h-2",
            familyId = "family-1",
            childId = "child-1",
            kind = "condition",
            name = "Nappy rash",
            note = "",
            cream = "Barrier cream",
            creamWhen = "At every change",
            audience = "parents",
            endedOn = "2026-12-10",
            authorId = "user-me",
        )

    // C5 as well: the family, baby and writer are the importing parent's.
    @Test
    fun `C5 the health profile comes back as it was, shared or not, into the family that brings it in`() {
        val back = read(health = listOf(egg, rash)).into(new).health
        val here = { row: HealthRow, id: String ->
            row.copy(
                id = id,
                familyId = "family-2",
                childId = "child-of-family-2",
                authorId = "user-new",
                importId = "import-1",
            )
        }
        assertEquals(listOf(here(egg, back[0].id), here(rash, back[1].id)), back)
        assertTrue(back.none { it.id == "h-1" || it.id == "h-2" })
        assertEquals(listOf("h-1"), read(health = listOf(egg)).into(old, setOf("h-1")).health.map { it.id })
    }

    @Test
    fun `a copy from before the health profile is still read`() {
        val entries = "Record id,Record type,Moment,Ended,Time zone,Data\n"
        val before = zip("entries.csv" to entries, "memories.csv" to "Record id,Data\n", "read-me.txt" to "Hello")
        val back = readImportFile(before.inputStream()).into(new)
        assertEquals(emptyList<HealthRow>(), back.health)
        assertEquals(emptyMap<String, Int>(), back.leftOut)
    }

    /** The photos of an old copy may be large, or cut short: its log is read without going through them. */
    @Test
    fun `a copy from before the health profile is read without its photos`() {
        val header = "Record id,Record type,Moment,Ended,Time zone,Data\n"
        val log = arrayOf("entries.csv" to header, "memories.csv" to "Record id,Data\n", "read-me.txt" to "Hello")
        val whole = zip(*log, "photos/a.jpg" to (1..5000).joinToString(), "photos/b.jpg" to "b")
        val cut = whole.copyOf(whole.size / 2)
        assertEquals(emptyMap<String, Int>(), readImportFile(cut.inputStream()).into(new).leftOut)
    }

    /** Kept out rather than guessed at: a wrong one could tell guests what a parent kept private. */
    @Test
    fun `an allergy or condition that cannot be read, or that the server would refuse, is counted`() {
        val broken =
            listOf(
                egg.copy(id = "a", kind = "operation"),
                egg.copy(id = "b", name = " "),
                egg.copy(id = "c", audience = "world"),
                egg.copy(id = "d", endedOn = "?"),
                egg.copy(id = "e", name = "a".repeat(101)),
                egg.copy(id = "f", note = "a".repeat(501)),
                egg.copy(id = "g", cream = "a".repeat(101)),
                egg.copy(id = "h", creamWhen = "a".repeat(201)),
            )
        val longest =
            egg.copy(
                name = "a".repeat(100),
                note = "a".repeat(500),
                cream = "a".repeat(100),
                creamWhen = "a".repeat(200),
            )
        val back = read(health = broken + longest).into(new)
        assertEquals(1, back.health.size)
        assertEquals(mapOf("record this app cannot read" to 8), back.leftOut)
        assertEquals(
            mapOf("no identifier in the file" to 1),
            read(health = listOf(egg.copy(id = ""))).into(new).leftOut,
        )
    }

    @Test
    fun `the summary's facts are the baby's name and how many photos are named`() {
        val file = read(every, listOf(smile))
        assertEquals(Triple("Mia", 1, 2), Triple(file.baby, file.babies, file.photos))
        assertEquals("Mia", read(memories = listOf(smile)).baby)
        assertNull(read().baby)
    }

    @Test
    fun `C5 records go to the family that brings them in, whatever family the copy is of`() {
        val back = read(every, listOf(smile)).into(new)
        val places = back.entries.map { listOf(it.familyId, it.childId, it.authorId, it.importId) }
        val mine = listOf("family-2", "child-of-family-2", "user-new", "import-1")
        assertEquals(listOf(mine), places.distinct())
        assertEquals(mine, back.memories.single().let { listOf(it.familyId, it.childId, it.authorId, it.importId) })
    }

    @Test
    fun `records still here keep their id, so they are recognised`() {
        val known = every.map { it.id }.toSet() + smile.id
        val back = read(every, listOf(smile)).into(old, known)
        assertEquals(known, (back.entries.map { it.id } + back.memories.map { it.id }).toSet())
    }

    /** The server never takes back a deleted record's id, and another family's id is not ours to use. */
    @Test
    fun `other records get a new id, the same each time`() {
        val file = read(every, listOf(smile))
        val ids = file.into(new).let { back -> back.entries.map { it.id } + back.memories.map { it.id } }
        assertEquals(every.size + 1, ids.distinct().size)
        assertTrue(ids.none { id -> id == smile.id || every.any { it.id == id } })
        assertEquals(ids, file.into(new).let { back -> back.entries.map { it.id } + back.memories.map { it.id } })
        assertNotEquals(
            ids.first(),
            file
                .into(old)
                .entries
                .first()
                .id,
        )
    }

    @Test
    fun `a feed still being timed does not start again`() {
        val running = entry("breastfeed", """{"side":"left"}""")
        assertEquals(mapOf("breastfeed that was still being timed" to 1), read(listOf(running)).into(new).leftOut)
        assertEquals(1, read(listOf(running)).into(old, setOf(running.id)).entries.size, "it is still here")
    }

    @Test
    fun `what cannot be read is counted, and the rest comes in`() {
        val broken =
            listOf(
                entry("sleep", """{"hours":2}"""),
                entry("vaccine", "{}", id = "e-2"),
                entry("vaccine", """{"name":"MMR"}""", id = "e-3").copy(occurredAt = "?"),
                entry("vaccine", """{"name":"MMR"}""", id = "e-4").copy(timeZone = "Mars/Base"),
                entry("vaccine", """{"name":"MMR"}""", id = "e-5", endedAt = "2026-12-18 00:00:00+00"),
            )
        val back = read(broken + every, listOf(smile.copy(occurredOn = "?"), smile.copy(id = "m-2"))).into(new)
        assertEquals(mapOf("record this app cannot read" to 6), back.leftOut)
        assertEquals(every.size to 1, back.entries.size to back.memories.size)
        assertEquals(mapOf("no identifier in the file" to 1), read(listOf(every[0].copy(id = ""))).into(new).leftOut)
    }

    /** A time zone may be an offset, and a cell that starts with + or - gets an apostrophe in the file. */
    @Test
    fun `text the file guards against formulas is read as it was`() {
        val offset = entry("vaccine", """{"name":"MMR"}""").copy(timeZone = "+02:00")
        assertEquals(
            "+02:00",
            read(listOf(offset))
                .into(new)
                .entries
                .single()
                .timeZone,
        )
    }

    @Test
    fun `a row that lost a cell is counted, a blank line is not`() {
        val header = "Record id,Record type,Moment,Ended,Time zone,Data"
        val entries = listOf(header, "e-1,vaccine", "", "").joinToString("\n")
        val memories = "Record id,Data\nm-1\n"
        val file = readImportFile(zip("entries.csv" to entries, "memories.csv" to memories).inputStream())
        assertEquals(mapOf("record this app cannot read" to 2), file.into(new).leftOut)
        assertEquals(0, file.photos)
    }

    @Test
    fun `a memory the server would refuse is left out`() {
        val limits = listOf(smile.copy(title = "a".repeat(200), note = "b".repeat(10_000)))
        assertEquals(1, read(memories = limits).into(new).memories.size)
        val over = listOf(smile.copy(title = "a".repeat(201)), smile.copy(id = "m2", note = "b".repeat(10_001)))
        assertEquals(mapOf("memory too long" to 2), read(memories = over).into(new).leftOut)
        val untitled = read(memories = listOf(smile.copy(title = " "))).into(new)
        assertEquals(mapOf("record this app cannot read" to 1), untitled.leftOut)
    }

    @Test
    fun `the other app's file is still read`() {
        val csv =
            "Type,Start Date/time (Epoch),Time Zone,Created By Caregiver,_activityKey,Photo," +
                "Profile Name,[Vaccine] Vaccine\n" +
                "Profile,1,Europe/Athens,Sam,p,,Mia,\nVaccine,1797538380000,Europe/Athens,Sam,k1,leg.jpg,,MMR"
        val file = readImportFile(csv.byteInputStream())
        assertEquals(Triple("Mia", 0, 0), Triple(file.baby, file.babies, file.photos))
        assertEquals(
            "vaccine",
            file
                .into(new)
                .entries
                .single()
                .type,
        )
    }

    @Test
    fun `another zip, or one without its columns, is not a copy`() {
        val memories = "Record id,Data\n"
        val entries = "Record id,Record type,Moment,Ended,Time zone,Data\n"
        val empty = readImportFile(zip("entries.csv" to entries, "memories.csv" to memories).inputStream())
        assertEquals(0, empty.into(new).entries.size)
        listOf(
            zip("holiday.txt" to "sun"),
            zip("entries.csv" to entries),
            zip("memories.csv" to memories),
            zip("entries.csv" to "a,b\n", "memories.csv" to memories),
            zip("entries.csv" to entries, "memories.csv" to "a,b\n"),
        ).forEach { assertThrows(IllegalArgumentException::class.java) { readImportFile(it.inputStream()) } }
    }

    @Test
    fun `a file inside that unpacks to far more than any log is refused`() {
        val bomb = zip("entries.csv" to "a".repeat(MAX_FILE_BYTES + 1), "memories.csv" to "")
        assertTrue(bomb.size < MAX_FILE_BYTES / 100)
        assertThrows(IOException::class.java) { readImportFile(bomb.inputStream()) }
    }
}
