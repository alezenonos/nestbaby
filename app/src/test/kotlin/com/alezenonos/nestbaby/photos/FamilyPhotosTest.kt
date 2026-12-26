package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.reports.ToldFailures
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.io.File
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyPhotosTest : FamilyPhotosSetup() {
    @RegisterExtension val told = ToldFailures()

    @Test
    fun `an added photo shows at once and its files follow its record to the store`() =
        test {
            val files = phone()
            val photos = backgroundScope.photos(files)
            photos.add("m1", listOf("beach"))
            val row = table.stored.value.single()
            assertEquals(listOf("fam1", "m1"), listOf(row.familyId, row.memoryId))
            assertEquals(listOf("k1", "user-me"), listOf(row.keyId, row.authorId))
            assertEquals("2026-12-23T10:00:00Z", row.createdAt)
            assertEquals(listOf(Photo(row.id, "m1", here = true, waiting = true)), photos.photos.value["m1"])
            assertEquals(emptyMap<String, ByteArray>(), server.files, "no file before the server has the record")

            table.unsent.clear()
            advanceTimeBy(4_000)
            assertEquals(setOf("fam1/${row.id}/small", "fam1/${row.id}/full"), server.files.keys)
            assertEquals(listOf(Photo(row.id, "m1", here = true, waiting = false)), photos.photos.value["m1"])
            val readable = server.files.values.any { String(it).contains("beach") }
            assertFalse(readable, "only encrypted files leave the phone")
        }

    @Test
    fun `a picture is read on the worker, not on the screen's thread`() =
        test {
            table.sendAtOnce = true
            var steps = 0
            val worker =
                object : CoroutineDispatcher() {
                    override fun dispatch(
                        context: CoroutineContext,
                        block: Runnable,
                    ) {
                        steps++
                        block.run()
                    }
                }
            val photos = backgroundScope.photos(worker = worker)
            photos.add("m1", listOf("beach"))
            val id =
                table.stored.value
                    .single()
                    .id
            assertArrayEquals("small beach".toByteArray(), photos.picture(id, PhotoSize.SMALL))
            assertTrue(steps > 0)
        }

    @Test
    fun `a saved photo keeps its name in the other app, and says when it cannot be added`() =
        test {
            val photos = backgroundScope.photos()
            var during = -1
            pictures.meanwhile = { during = runBlocking { photos.waitingCount() } }
            assertNull(photos.addSaved(SavedPhoto("m1", "smile.jpg", "beach")))
            assertEquals(1, during, "leaving meanwhile would lose it")
            assertEquals(
                "smile.jpg",
                table.stored.value
                    .single()
                    .sourceName,
            )
            assertEquals(
                "smile.jpg",
                photos.photos.value["m1"]!!
                    .single()
                    .sourceName,
            )
            assertEquals(NOT_ADDED, photos.addSaved(SavedPhoto("m1", "b.jpg", "broken")))
            table.memoryComes = false
            assertEquals(MEMORY_GONE, photos.addSaved(SavedPhoto("m2", "c.jpg", "beach")))
            context.value = null
            assertEquals(NOT_ADDED, photos.addSaved(SavedPhoto("m1", "c.jpg", "beach")))
            assertEquals(1, table.stored.value.size)
            assertEquals(0, photos.waitingCount())
        }

    /** Save a copy design, "The reminder": each photo is counted on one phone, and one who left counts on none. */
    @Test
    fun `it says which photos the other parent added, and the photos of one who left are this parent's`() =
        test {
            table.stored.value = listOf("user-sam", "user-me", "gone").map { row("photo of $it").copy(authorId = it) }
            context.value = Parent(other = "user-sam")
            val photos = backgroundScope.photos()
            val notMine = photos.photos.value["m1"]!!.filterNot { it.mine }
            assertEquals(listOf("photo of user-sam"), notMine.map { it.id })
            context.value = Parent(members = 1)
            assertEquals(listOf(true, true, true), photos.photos.value["m1"]!!.map { it.mine })
        }

    @Test
    fun `all the photos are given only once the phone has read which there are`() =
        test {
            table.stored.value = listOf(row("p1"))
            context.value = null
            val photos = backgroundScope.photos()
            val all = backgroundScope.async(start = CoroutineStart.UNDISPATCHED) { photos.all() }
            assertFalse(all.isCompleted)
            context.value = Parent()
            assertEquals(listOf("p1"), all.await().getValue("m1").map { it.id })
        }

    @Test
    fun `it says how large the full photos on this phone are, also when one arrives`() =
        test {
            val files = phone()
            table.stored.value = listOf(row("p1"), row("p2"))
            files.save("p1", PhotoSize.FULL, ByteArray(7))
            val sizes = backgroundScope.photos(files).fullSizes
            assertEquals(mapOf("p1" to 7L), sizes.first())
            val both = backgroundScope.async(start = CoroutineStart.UNDISPATCHED) { sizes.first { it.size == 2 } }
            files.save("p2", PhotoSize.FULL, ByteArray(9))
            assertEquals(mapOf("p1" to 7L, "p2" to 9L), both.await())
        }

    @Test
    fun `a photo whose file has not arrived is a placeholder, and is asked for again`() =
        test {
            server.known = listOf(server.key)
            table.stored.value = listOf(row("p1"))
            val photos = backgroundScope.photos()
            assertEquals(listOf(Photo("p1", "m1", here = false)), photos.photos.value["m1"])
            assertEquals(listOf(false), photos.photos.value["m1"]!!.map { it.here })
            assertNull(photos.picture("p1", PhotoSize.SMALL))
            assertNull(photos.picture("p1", PhotoSize.FULL))
            assertNull(photos.picture("no such photo", PhotoSize.SMALL))
            server.files["fam1/p1/small"] = PhotoLock.lock("late".toByteArray(), photoKey, "p1/small")
            advanceTimeBy(4_000)
            assertArrayEquals("late".toByteArray(), photos.picture("p1", PhotoSize.SMALL))
            assertTrue(
                photos.photos.value["m1"]!!
                    .single()
                    .here,
            )
        }

    @Test
    fun `without signal it waits longer each time, ten minutes at most, and then uploads`() =
        test {
            table.sendAtOnce = true
            server.known = listOf(server.key)
            val photos = backgroundScope.photos()
            server.offline = true
            photos.add("m1", listOf("beach"))
            val soon = server.tries
            advanceTimeBy(3_100)
            assertEquals(soon + 1, server.tries)
            advanceTimeBy(6_000)
            assertEquals(soon + 2, server.tries)
            advanceTimeBy(3_600_000)
            val before = server.tries
            advanceTimeBy(600_100)
            assertEquals(before + 1, server.tries)
            assertEquals(1, photos.waitingCount())
            server.offline = false
            advanceTimeBy(600_100)
            assertEquals(2, server.files.size)
            assertEquals(0, photos.waitingCount())
        }

    @Test
    fun `a photo whose record still waits is counted with the phone's other changes, not twice`() =
        test {
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("one", "two"))
            assertEquals(2, table.unsent.size)
            assertEquals(0, photos.waitingCount())
            table.unsent.remove(table.unsent.first())
            assertEquals(1, photos.waitingCount())
        }

    @Test
    fun `a phone that has the family's key adds a photo without asking the server`() =
        test {
            val photos = backgroundScope.photos()
            val before = server.tries
            photos.add("m1", listOf("beach"))
            assertEquals(1, table.stored.value.size)
            assertEquals(before, server.tries)
        }

    @Test
    fun `with everything in its place it asks nothing more`() =
        test {
            table.sendAtOnce = true
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("beach"))
            advanceTimeBy(60_000)
            val before = server.tries
            advanceTimeBy(3_600_000)
            assertEquals(before, server.tries)
        }

    @Test
    fun `an upload cut off between the two files finishes with the other`() =
        test {
            table.sendAtOnce = true
            server.refuse = { it.endsWith("/full") }
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("beach"))
            assertEquals(1, server.files.size)
            assertEquals(1, photos.waitingCount())
            server.refuse = { false }
            advanceTimeBy(4_000)
            assertEquals(2, server.files.size)
            assertEquals(0, photos.waitingCount())
        }

    @Test
    fun `a removed photo goes from the records and its files from the phone`() =
        test {
            val files = phone()
            val photos = backgroundScope.photos(files)
            photos.add("m1", listOf("one", "two"))
            val (one, two) = photos.photos.value["m1"]!!.map { it.id }
            photos.remove(setOf(one))
            assertEquals(listOf(two), photos.photos.value["m1"]!!.map { it.id })
            assertEquals(setOf(two), files.here())
            assertEquals(setOf(two), files.waiting())
        }

    @Test
    fun `a photo that takes the place of another is added once that one is gone`() =
        test {
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("one"))
            val one = table.ids().single()
            table.beforeDelete = { delay(5_000) }
            photos.remove(setOf(one))
            photos.add("m1", listOf("two"))
            assertEquals(setOf(one), table.ids(), "the memory could be full until then")
            advanceTimeBy(5_100)
            assertEquals(1, table.ids().size)
            assertFalse(one in table.ids())
        }

    @Test
    fun `a photo the full store refuses waits on this phone and goes up when there is room`() =
        test {
            table.sendAtOnce = true
            server.known = listOf(server.key)
            server.refuse = { true }
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("beach"))
            advanceTimeBy(3_600_000)
            val id = table.ids().single()
            assertEquals(listOf(Photo(id, "m1", waiting = true)), photos.photos.value["m1"])
            assertEquals(1, photos.waitingCount())
            server.refuse = { false }
            advanceTimeBy(600_100)
            assertEquals(listOf(Photo(id, "m1")), photos.photos.value["m1"])
            assertEquals(2, server.files.size)
        }

    @Test
    fun `photos show in the order they were added`() =
        test {
            server.known = listOf(server.key)
            table.stored.value =
                listOf(
                    row("a", createdAt = "2026-12-23 11:00:00Z"),
                    row("b", createdAt = "2026-12-23 09:00:00Z"),
                    row("c", memory = "m2"),
                )
            val photos = backgroundScope.photos()
            assertEquals(listOf("b", "a"), photos.photos.value["m1"]!!.map { it.id })
            assertEquals(listOf("c"), photos.photos.value["m2"]!!.map { it.id })
        }

    @Test
    fun `a photo can be taken with the family's key on the phone, or once the server gives it`() =
        test {
            server.offline = true
            val photos = backgroundScope.photos()
            assertFalse(photos.canAdd(), "no key yet: a photo taken now would be lost")
            server.offline = false
            assertTrue(photos.canAdd(), "the server has one")
            server.offline = true
            assertTrue(photos.canAdd(), "and it stays on the phone")
            context.value = null
            assertFalse(photos.canAdd(), "signed out")
        }

    @Test
    fun `a phone that never had the family's key says so, and adds nothing`() =
        test {
            server.offline = true
            val photos = backgroundScope.photos()
            val said = mutableListOf<String>()
            backgroundScope.launch { photos.problems.collect { said += it } }
            photos.add("m1", listOf("beach", "park"))
            assertEquals(listOf(NO_KEY_YET), said)
            assertEquals(emptyList<PhotoRow>(), table.stored.value)
        }

    @Test
    fun `a picture that cannot be read is said once, and the others are added`() =
        test {
            val photos = backgroundScope.photos()
            val said = mutableListOf<String>()
            backgroundScope.launch { photos.problems.collect { said += it } }
            photos.add("m1", listOf("broken", "beach", "broken"))
            assertEquals(listOf(NOT_ADDED), said)
            assertEquals(1, table.stored.value.size)
        }

    @Test
    fun `a photo for a memory that was never saved leaves nothing`() =
        test {
            val files = phone()
            table.memoryComes = false
            val photos = backgroundScope.photos(files)
            val said = mutableListOf<String>()
            backgroundScope.launch { photos.problems.collect { said += it } }
            photos.add("m1", listOf("beach"))
            assertEquals(emptyList<PhotoRow>(), table.stored.value)
            assertEquals(emptySet<String>(), files.here())
            assertEquals(emptyList<String>(), said)
        }

    @Test
    fun `after a parent leaves, the next photo uses the family's new key and old ones still open`() =
        test {
            table.sendAtOnce = true
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("before"))
            val before = table.stored.value.single()
            server.known =
                listOf(
                    FamilyKey("k1", server.key.secret, inUse = false),
                    FamilyKey("k2", PhotoLock.newKey(), inUse = true),
                )
            context.value = Parent(members = 1)
            photos.add("m1", listOf("after"))
            val after = table.stored.value.last()
            assertEquals(listOf("k1", "k2"), listOf(before.keyId, after.keyId))
            assertArrayEquals("small before".toByteArray(), photos.picture(before.id, PhotoSize.SMALL))
            assertArrayEquals("small after".toByteArray(), photos.picture(after.id, PhotoSize.SMALL))
        }

    @Test
    fun `a photo locked with a key this phone does not have makes it ask for the keys`() =
        test {
            val photos = backgroundScope.photos()
            val newer = FamilyKey("k2", PhotoLock.newKey(), inUse = true)
            server.known = listOf(server.key, newer)
            server.files["fam1/p1/small"] = PhotoLock.lock("new".toByteArray(), photoKey, "p1/small")
            table.stored.value = listOf(row("p1", key = newer))
            assertArrayEquals("new".toByteArray(), photos.picture("p1", PhotoSize.SMALL))
        }

    @Test
    fun `pictures still being made ready count as waiting until they are saved or given up`() =
        test {
            table.sendAtOnce = true
            val photos = backgroundScope.photos()
            var during = -1
            pictures.meanwhile = { during = runBlocking { photos.waitingCount() } }
            photos.add("m1", listOf("broken"))
            assertEquals(1, during)
            assertEquals(0, photos.waitingCount())
        }

    @Test
    fun `a photo that cannot be marked as waiting is not added`() =
        test {
            // The phone fills up once the two copies are written.
            val full = PhotoFiles(File(folder, "a")) { name -> !name.endsWith(".waiting") }
            val photos = backgroundScope.photos(full)
            val said = mutableListOf<String>()
            backgroundScope.launch { photos.problems.collect { said += it } }
            photos.add("m1", listOf("beach"))
            assertEquals(listOf(NOT_ADDED), said)
            assertEquals(emptyList<PhotoRow>(), table.stored.value)
        }

    @Test
    fun `a copy damaged on this phone is fetched again when it is opened`() =
        test {
            val files = phone()
            server.known = listOf(server.key)
            server.files["fam1/p1/small"] = PhotoLock.lock("good".toByteArray(), photoKey, "p1/small")
            table.stored.value = listOf(row("p1"))
            val photos = backgroundScope.photos(files)
            files.save("p1", PhotoSize.SMALL, ByteArray(0))
            assertArrayEquals("good".toByteArray(), photos.picture("p1", PhotoSize.SMALL))
        }

    @Test
    fun `a photo whose key is missing is not downloaded over and over`() =
        test {
            server.known = listOf(server.key)
            val lost = FamilyKey("lost", PhotoLock.newKey(), inUse = false)
            server.files["fam1/p1/small"] = PhotoLock.lock("x".toByteArray(), photoKey, "p1/small")
            table.stored.value = listOf(row("p1", key = lost))
            backgroundScope.photos()
            advanceTimeBy(60_000)
            assertEquals(0, server.downloads)
        }

    @Test
    fun `after signing out and in again the family's key is asked for before it is needed`() =
        test {
            val files = phone()
            val photos = backgroundScope.photos(files)
            context.value = null
            files.clear()
            context.value = Parent()
            server.offline = true
            photos.add("m1", listOf("beach"))
            assertEquals(1, table.stored.value.size)
        }

    @Test
    fun `another parent who signs in on this phone starts without the photos of the first`() =
        test {
            val files = phone()
            val photos = backgroundScope.photos(files)
            photos.add("m1", listOf("beach"))
            val id =
                table.stored.value
                    .single()
                    .id
            context.value = null
            context.value = Parent()
            advanceTimeBy(1_000)
            assertEquals(setOf(id), files.here(), "the same parent finds theirs")
            context.value = Parent(authorId = "user-other")
            advanceTimeBy(1_000)
            assertNull(files.read(id, PhotoSize.FULL))
        }

    @Test
    fun `a picture whose app fails gives no preview`() =
        test {
            pictures.meanwhile = { error("the other app failed") }
            assertNull(backgroundScope.photos().preview("beach"))
            assertEquals(listOf("the other app failed"), told.messages)
        }

    @Test
    fun `a damaged file in the store is not kept, nor downloaded over and over`() =
        test {
            val files = phone()
            server.known = listOf(server.key)
            server.files["fam1/p1/small"] = byteArrayOf(1, 2, 3)
            server.files["fam1/p1/full"] = byteArrayOf(1, 2, 3)
            table.stored.value = listOf(row("p1"))
            backgroundScope.photos(files)
            advanceTimeBy(60_000)
            assertEquals(emptySet<String>(), files.here())
            assertEquals(2, server.downloads)
            assertEquals(emptyList<String>(), server.received, "nobody has it")
        }

    @Test
    fun `nobody signed in, or a guest, sees and asks nothing`() =
        test {
            context.value = null
            table.stored.value = listOf(row("p1"))
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("beach"))
            advanceTimeBy(60_000)
            assertEquals(emptyMap<String, List<Photo>>(), photos.photos.value)
            assertNull(photos.picture("p1", PhotoSize.FULL))
            assertEquals(0, server.tries)
            assertEquals(1, table.stored.value.size)
        }

    @Test
    fun `signing out while a picture is made ready saves nothing for the next parent`() =
        test {
            val files = phone()
            val photos = backgroundScope.photos(files)
            pictures.meanwhile = {
                context.value = null
                files.clear()
            }
            photos.add("m1", listOf("beach"))
            assertEquals(emptyList<PhotoRow>(), table.stored.value)
            assertEquals(emptySet<String>(), files.here())
        }

    @Test
    fun `a full phone says the photo was not added, and carries on`() =
        test {
            // A file where the folder should be: nothing can be written.
            File(folder, "full").writeText("")
            val photos = backgroundScope.photos(phone("full"))
            val said = mutableListOf<String>()
            backgroundScope.launch { photos.problems.collect { said += it } }
            server.known = listOf(server.key)
            photos.add("m1", listOf("beach"))
            assertEquals(1, said.size)
            assertEquals(emptyList<PhotoRow>(), table.stored.value)
        }

    @Test
    fun `a database that refuses a photo leaves no file behind and does not stop the next one`() =
        test {
            val files = phone()
            val photos = backgroundScope.photos(files)
            val said = mutableListOf<String>()
            backgroundScope.launch { photos.problems.collect { said += it } }
            table.broken = true
            photos.add("m1", listOf("beach"))
            photos.remove(setOf("p1"))
            assertEquals(listOf(NOT_ADDED), said)
            assertEquals(0, photos.waitingCount(), "nothing left that could be uploaded")
            table.broken = false
            photos.add("m1", listOf("park"))
            assertEquals(
                setOf(
                    table.stored.value
                        .single()
                        .id,
                ),
                files.here(),
            )
        }

    @Test
    fun `a picked photo can be seen before it is saved`() =
        test {
            assertArrayEquals("small beach".toByteArray(), backgroundScope.photos().preview("beach"))
        }
}
