package com.alezenonos.nestbaby.photos

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A saved copy is read as it was saved, and nothing of it stays on the phone unencrypted. */
@OptIn(ExperimentalCoroutinesApi::class)
class ZippedPhotosTest(
    @param:TempDir private val cache: File,
) {
    private val place get() = File(cache, "copies/one")

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
            }
        }
        return bytes.toByteArray()
    }

    private fun photos(open: () -> InputStream?) = ZippedPhotos(place, UnconfinedTestDispatcher(), open)

    private fun photos(vararg files: Pair<String, String>) = photos { ByteArrayInputStream(zip(*files)) }

    private fun left() =
        cache
            .walk()
            .filter { it.isFile }
            .map { it.name }
            .toList()

    @Test
    fun `the files in the copy are listed by their own names`() =
        runTest {
            val listed = photos("entries.csv" to "x", "photos/" to "", "photos/a.jpg" to "a", "photos/b.jpg" to "b")
            assertEquals(listOf("entries.csv", "a.jpg", "b.jpg"), listed.files().map { it.name })
        }

    @Test
    fun `the picked file is let go once the copy is here`() =
        runTest {
            var closed = false
            val picked =
                object : FilterInputStream(ByteArrayInputStream(zip("photos/a.jpg" to "a"))) {
                    override fun close() {
                        closed = true
                    }
                }
            assertEquals(1, photos { picked }.files().size)
            assertTrue(closed)
        }

    @Test
    fun `one photo at a time is taken out, to a place the app can read`() =
        runTest {
            val copy = photos("photos/a.jpg" to "first photo", "photos/b.jpg" to "second")
            val (a, b) = copy.files()
            assertEquals(1, left().size, "only the copy itself")
            assertEquals("first photo", File(URI(copy.ready(a.address))).readText())
            assertEquals("second", File(URI(copy.ready(b.address))).readText())
            assertEquals(2, left().size, "the copy and the last photo")
            assertThrows<IOException> { copy.ready("photos/c.jpg") }
        }

    @Test
    fun `a name that points out of the copy's place is not followed`() =
        runTest {
            val copy = photos("../../../outside.jpg" to "x")
            copy.ready(copy.files().single().address)
            assertTrue(cache.walk().filter { it.isFile }.all { it.parentFile == place })
            assertFalse(left().contains("outside.jpg"))
        }

    @Test
    fun `nothing is left once it is closed`() =
        runTest {
            val copy = photos("photos/a.jpg" to "a")
            copy.ready(copy.files().single().address)
            copy.close()
            assertFalse(place.exists())
            assertThrows<Exception> { copy.ready("photos/a.jpg") }
            assertFalse(place.exists())
            copy.close()
        }

    @Test
    fun `what is no saved copy cannot be opened, and leaves nothing`() =
        runTest {
            val whole = zip("photos/a.jpg" to "a".repeat(100))
            for (bytes in listOf("not a zip".toByteArray(), ByteArray(0), whole.copyOf(whole.size / 2), null)) {
                val copy = photos { bytes?.let(::ByteArrayInputStream) }
                assertThrows<IOException> { copy.files() }
                copy.close()
                assertFalse(place.exists())
            }
        }

    @Test
    fun `leaving while the copy is still arriving stops it and leaves nothing`() =
        runTest {
            var reads = 0
            lateinit var copy: ZippedPhotos
            val endless =
                object : FilterInputStream(ByteArrayInputStream(ByteArray(0))) {
                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int {
                        if (++reads == 3) copy.close()
                        check(reads < 10) { "still reading" }
                        return len
                    }
                }
            copy = photos { endless }
            assertThrows<IOException> { copy.files() }
            assertFalse(place.exists())
        }

    @Test
    fun `leaving before it starts leaves nothing`() =
        runTest {
            val copy = photos("photos/a.jpg" to "a")
            copy.close()
            assertThrows<IOException> { copy.files() }
            assertFalse(place.exists())
        }
}
