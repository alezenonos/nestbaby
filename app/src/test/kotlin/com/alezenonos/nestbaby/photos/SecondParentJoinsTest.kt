package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * A parent who logged alone for months, a photo on each of sixty memories, is joined by the other parent. Two
 * phones, each with its own files, over a store that behaves as the server does: 50 MB of waiting files at
 * most, and an hourly clean-up that takes away what both parents have.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SecondParentJoinsTest {
    @TempDir lateinit var folder: File

    private val records = FakeTable().apply { sendAtOnce = true }
    private val store = PassingStore(records)

    @Test
    fun `every older photo reaches a parent who joins later, on its own memory`() =
        test {
            store.fullSize = 500_000L
            val first = Phone("first")
            first.open(this)
            first.addPhotos()
            advanceTimeBy(HOUR)
            assertEquals(0, store.uploads, "nobody to send them to yet")

            val second = join(first)
            advanceTimeBy(TEN_MINUTES)
            second.assertHasEveryPhoto()
            assertEquals(2 * PHOTOS, store.uploads, "30 MB fits at once, and each file goes up once")
            advanceTimeBy(HOUR)
            assertEquals(emptySet<String>(), store.files.keys, "the server keeps none")
            first.assertHasEveryPhoto()
            second.assertHasEveryPhoto()
        }

    @Test
    fun `more than fits on the server at once goes in turns`() =
        test {
            val first = Phone("first")
            first.open(this)
            first.addPhotos()
            val second = join(first)

            // Of sixty photos of 4 MB, thirteen reach the limit. The clean-up is not due yet.
            advanceTimeBy(HALF_AN_HOUR)
            assertEquals(13, second.files.here(PhotoSize.FULL).size)
            assertEquals(47, first.files.waiting().size)

            // The other 47 take four more clean-ups.
            advanceTimeBy(4 * HOUR)
            second.assertHasEveryPhoto()
            first.assertHasEveryPhoto()
            assertEquals(emptySet<String>(), first.files.waiting())
            advanceTimeBy(HOUR)
            assertEquals(emptySet<String>(), store.files.keys)
        }

    @Test
    fun `closing either app partway loses nothing, and it carries on when opened again`() =
        test {
            val first = Phone("first")
            first.open(this)
            first.addPhotos()
            val second = join(first)

            advanceTimeBy(5 * STEP)
            first.close()
            advanceTimeBy(HOUR)
            val sent = PHOTOS - first.files.waiting().size
            assertTrue(sent in 1 until PHOTOS, "closed partway: $sent sent")
            assertTrue(second.files.here(PhotoSize.FULL).size <= sent + 1, "nothing more comes while it is closed")

            first.open(this)
            advanceTimeBy(20 * STEP)
            second.close()
            val fetched = second.files.here(PhotoSize.FULL).size
            assertTrue(fetched in 1 until PHOTOS, "closed partway: $fetched fetched")
            advanceTimeBy(3 * HOUR)
            assertEquals(fetched, second.files.here(PhotoSize.FULL).size)
            assertEquals(PHOTOS, first.files.here(PhotoSize.FULL).size, "the only copies stay")
            assertTrue(first.files.waiting().isNotEmpty(), "the store is full until the second phone has some more")

            second.open(this)
            advanceTimeBy(6 * HOUR)
            second.assertHasEveryPhoto()
            first.assertHasEveryPhoto()
            assertEquals(emptySet<String>(), store.files.keys)
        }

    private fun test(body: suspend TestScope.() -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            backgroundScope.launch { store.clearEveryHour() }
            body()
        }

    /** The other parent accepts the invite and opens the app; the first phone hears of it. */
    private fun TestScope.join(first: Phone): Phone {
        val second = Phone("second")
        first.family.value = Member("first", hasOtherParent = true)
        second.family.value = Member("second", hasOtherParent = true)
        second.open(this)
        return second
    }

    private data class Member(
        override val authorId: String,
        override val hasOtherParent: Boolean,
    ) : LogContext {
        override val familyId = "fam1"
        override val childId = "child1"

        override fun nameOf(userId: String) = userId
    }

    /** A parent's phone. Its files stay when the app closes. */
    private inner class Phone(
        private val name: String,
    ) {
        val family = MutableStateFlow<LogContext?>(Member(name, hasOtherParent = false))
        val files get() = PhotoFiles(File(folder, name))
        private lateinit var app: CoroutineScope
        private lateinit var photos: FamilyPhotos

        fun open(test: TestScope) {
            val whole = test.backgroundScope.coroutineContext
            app = CoroutineScope(whole + Job(whole[Job]))
            val mine = files
            val owner = PhotosOwner(File(folder, "$name-owner"), mine)
            val parts = PhotoParts(records, store.For(name), mine, TestSafe, FakePictures(), owner)
            photos = FamilyPhotos(parts, family, app, UnconfinedTestDispatcher(test.testScheduler))
        }

        fun close() = app.cancel()

        fun addPhotos() = repeat(PHOTOS) { photos.add("m$it", listOf("picture $it")) }

        suspend fun assertHasEveryPhoto() {
            assertEquals((0 until PHOTOS).map { "m$it" }.toSet(), photos.photos.value.keys)
            repeat(PHOTOS) {
                val photo =
                    photos.photos.value
                        .getValue("m$it")
                        .single()
                assertEquals(Photo(photo.id, "m$it"), photo, "on the $name phone")
                assertArrayEquals("small picture $it".toByteArray(), photos.picture(photo.id, PhotoSize.SMALL))
                assertArrayEquals("full picture $it".toByteArray(), photos.picture(photo.id, PhotoSize.FULL))
            }
        }
    }

    /** The server's rules for photo files: see `supabase/migrations`, the photo handover and the photo limits. */
    private class PassingStore(
        private val records: FakeTable,
    ) {
        val files = mutableMapOf<String, ByteArray>()
        var uploads = 0

        /** What a full copy counts as; the test's own files are a few bytes. */
        var fullSize = 4 * MB
        private val key = FamilyKey("k1", PhotoLock.newKey(), inUse = true)
        private val receipts = mutableSetOf<Pair<String, String>>()

        suspend fun clearEveryHour() {
            while (true) {
                delay(HOUR)
                val handedOver =
                    records.stored.value
                        .map { it.id }
                        .filter { id -> listOf("first", "second").all { it to id in receipts } }
                files.keys.removeAll { it.split("/")[1] in handedOver }
                records.stored.value =
                    records.stored.value.map { if (it.id in handedOver) it.copy(deliveredAt = "handed over") else it }
            }
        }

        inner class For(
            private val parent: String,
        ) : PhotoServer {
            override suspend fun keys(familyId: String) = listOf(key)

            override suspend fun upload(
                path: String,
                bytes: ByteArray,
            ): Boolean {
                delay(STEP)
                val open = records.stored.value.any { it.id == path.split("/")[1] && it.deliveredAt == null }
                val room = files.keys.count { it.endsWith("/full") } * fullSize < 50 * MB
                if (path !in files && open && room) {
                    files[path] = bytes
                    uploads++
                }
                return path in files
            }

            override suspend fun download(path: String): ByteArray? {
                delay(STEP)
                return files[path]
            }

            override suspend fun received(ids: List<String>): Boolean {
                receipts += ids.map { parent to it }
                return true
            }
        }
    }

    private companion object {
        const val PHOTOS = 60
        const val MB = 1024L * 1024
        const val STEP = 1_000L
        const val TEN_MINUTES = 600_000L
        const val HALF_AN_HOUR = 1_800_000L
        const val HOUR = 3_600_000L
    }
}
