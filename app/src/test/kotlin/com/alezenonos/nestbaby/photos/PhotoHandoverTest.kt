package com.alezenonos.nestbaby.photos

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** The server only passes photos on: how they reach the other parent, and what happens to the only copies. */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoHandoverTest : FamilyPhotosSetup() {
    @Test
    fun `the other parent's phone fetches both copies by itself, and then says that it has the photo`() =
        test {
            val mine = backgroundScope.photos()
            table.sendAtOnce = true
            mine.add("m1", listOf("beach"))
            advanceTimeBy(4_000)
            val id =
                table.stored.value
                    .single()
                    .id
            assertEquals(listOf(id), server.received, "the phone that added it has it, once it is in the store")

            val theirs = backgroundScope.photos(phone("b"))
            assertEquals(listOf(id, id), server.received)
            server.offline = true
            assertEquals(listOf(Photo(id, "m1")), theirs.photos.value["m1"])
            assertArrayEquals("small beach".toByteArray(), theirs.picture(id, PhotoSize.SMALL))
            assertArrayEquals("full beach".toByteArray(), theirs.picture(id, PhotoSize.FULL))
            advanceTimeBy(3_600_000)
            assertEquals(2, server.received.size, "said once")
        }

    @Test
    fun `a photo is not confirmed before its full copy is here`() =
        test {
            server.known = listOf(server.key)
            server.files["fam1/p1/small"] = PhotoLock.lock("small".toByteArray(), photoKey, "p1/small")
            table.stored.value = listOf(row("p1"))
            backgroundScope.photos()
            assertEquals(emptyList<String>(), server.received)
            server.files["fam1/p1/full"] = PhotoLock.lock("full".toByteArray(), photoKey, "p1/full")
            advanceTimeBy(4_000)
            assertEquals(listOf("p1"), server.received)
        }

    @Test
    fun `a damaged copy is fetched again before the phone says that it has the photo`() =
        test {
            server.known = listOf(server.key)
            for (size in listOf("small", "full")) {
                server.files["fam1/p1/$size"] = PhotoLock.lock(size.toByteArray(), photoKey, "p1/$size")
            }
            val files = phone()
            files.save("p1", PhotoSize.SMALL, "damaged".toByteArray())
            files.save("p1", PhotoSize.FULL, "damaged".toByteArray())
            table.stored.value = listOf(row("p1"))
            server.refuse = { true }
            val photos = backgroundScope.photos(files)
            assertEquals(emptyList<String>(), server.received)
            server.refuse = { false }
            advanceTimeBy(4_000)
            assertEquals(listOf("p1"), server.received)
            server.offline = true
            assertArrayEquals("full".toByteArray(), photos.picture("p1", PhotoSize.FULL))
        }

    @Test
    fun `the phone's log being cleared under a running round takes no photo with it`() =
        test {
            table.sendAtOnce = true
            context.value = Parent(members = 1)
            val files = phone()
            val photos = backgroundScope.photos(files)
            photos.add("m1", listOf("beach"))
            val before = files.here(PhotoSize.FULL)
            table.cleared = true
            table.stored.value = emptyList()
            advanceTimeBy(60_000)
            assertEquals(1, before.size)
            assertEquals(before, files.here(PhotoSize.FULL))
        }

    @Test
    fun `a confirmation that did not arrive is sent again, and the next parent on this phone sends their own`() =
        test {
            table.sendAtOnce = true
            server.takesReceipts = false
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("beach"))
            assertEquals(emptyList<String>(), server.received)
            server.takesReceipts = true
            advanceTimeBy(4_000)
            assertEquals(1, server.received.size)
            context.value = Parent(authorId = "user-sam")
            assertEquals(2, server.received.size)
        }

    @Test
    fun `the only parent's photos stay on the phone until another parent joins`() =
        test {
            table.sendAtOnce = true
            context.value = Parent(members = 1)
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("beach"))
            advanceTimeBy(60_000)
            assertEquals(emptyMap<String, ByteArray>(), server.files)
            assertEquals(emptyList<String>(), server.received)
            assertFalse(
                photos.photos.value["m1"]!!
                    .single()
                    .waiting,
                "there is nobody to upload it for",
            )
            val before = server.tries
            advanceTimeBy(3_600_000)
            assertEquals(before, server.tries)
            assertEquals(1, photos.leavingCount(), "a sign-out would lose it")
            assertEquals(0, photos.waitingCount(), "leaving nothing for a server that does not want it")

            context.value = Parent()
            assertEquals(2, server.files.size)
            assertEquals(1, server.received.size)
        }

    @Test
    fun `a photo that was handed over is not asked for, and one that is not here says so`() =
        test {
            server.known = listOf(server.key)
            table.stored.value = listOf(row("p1").copy(deliveredAt = "2026-12-23 11:07:00Z"))
            val photos = backgroundScope.photos()
            advanceTimeBy(3_600_000)
            assertNull(photos.picture("p1", PhotoSize.FULL))
            assertEquals(0, server.downloads)
            assertEquals(emptyList<String>(), server.received)
            assertEquals(listOf(Photo("p1", "m1", here = false, gone = true)), photos.photos.value["m1"])
        }

    @Test
    fun `a saved copy brings a photo back to its record, which stays as it is`() =
        test {
            server.known = listOf(server.key)
            val record = row("p1").copy(deliveredAt = "2026-12-23 11:07:00Z")
            table.stored.value = listOf(record)
            val photos = backgroundScope.photos()
            assertNull(photos.addSaved(SavedPhoto("m1", "2026-12-23-p1.jpg", "beach", id = "p1")))
            assertEquals(listOf(Photo("p1", "m1")), photos.photos.value["m1"])
            assertArrayEquals("full beach".toByteArray(), photos.picture("p1", PhotoSize.FULL))
            assertEquals(listOf(record), table.stored.value)
            assertEquals(emptyMap<String, ByteArray>(), server.files)
            assertEquals(NOT_ADDED, photos.addSaved(SavedPhoto("m1", "x.jpg", "broken", id = "p1")))
            assertEquals(MEMORY_GONE, photos.addSaved(SavedPhoto("m1", "x.jpg", "beach", id = "p2")))
        }

    @Test
    fun `an only parent's lost photo comes back from a saved copy, and goes to a parent who joins later`() =
        test {
            server.known = listOf(server.key)
            table.stored.value = listOf(row("p1"))
            context.value = Parent(members = 1)
            val photos = backgroundScope.photos()
            assertEquals(listOf(Photo("p1", "m1", here = false, gone = true)), photos.photos.value["m1"])
            assertEquals(NOT_ADDED, photos.addSaved(SavedPhoto("m1", "x.jpg", "broken", id = "p1")))
            assertNull(photos.addSaved(SavedPhoto("m1", "2026-12-23-p1.jpg", "beach", id = "p1")))
            assertEquals(listOf(Photo("p1", "m1")), photos.photos.value["m1"])
            assertEquals(emptyMap<String, ByteArray>(), server.files)
            assertEquals(emptyList<String>(), server.received)

            context.value = Parent()
            assertEquals(setOf("fam1/p1/small", "fam1/p1/full"), server.files.keys)
            assertEquals(listOf("p1"), server.received)
        }

    @Test
    fun `a photo that is not here while there is another parent may still arrive`() =
        test {
            server.known = listOf(server.key)
            table.stored.value = listOf(row("p1"))
            val photos = backgroundScope.photos()
            assertEquals(listOf(Photo("p1", "m1", here = false)), photos.photos.value["m1"])
        }

    @Test
    fun `a photo comes back only once this phone has the key it is locked with`() =
        test {
            server.offline = true
            table.stored.value = listOf(row("p1").copy(deliveredAt = "2026-12-23 11:07:00Z"))
            val photos = backgroundScope.photos()
            val copy = SavedPhoto("m1", "2026-12-23-p1.jpg", "beach", id = "p1")
            assertEquals(NO_KEY_YET, photos.addSaved(copy))
            server.offline = false
            assertNull(photos.addSaved(copy))
        }

    @Test
    fun `signing out would take every photo off this phone, so all are counted`() =
        test {
            table.sendAtOnce = true
            val photos = backgroundScope.photos()
            photos.add("m1", listOf("one", "two"))
            assertEquals(0, photos.waitingCount())
            assertEquals(2, photos.leavingCount())
            server.known = listOf(server.key)
            table.stored.value += row("p1")
            assertEquals(2, photos.leavingCount(), "one that is not here cannot be lost here")
        }
}
