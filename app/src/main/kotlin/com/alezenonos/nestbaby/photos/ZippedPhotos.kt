package com.alezenonos.nestbaby.photos

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipFile

const val COPY_UNREADABLE =
    "The file couldn't be opened. Nothing was added. Choose the whole .zip file, and check that this phone has " +
        "free space for it."

/** Where copies are while their photos are taken out, in the app's own [cache]; nothing in it outlives the app. */
fun openCopies(cache: File) = File(cache, "saved-copies")

/**
 * The photos in the saved copy that [open] gives, or in any other zip file. The copy may be in the cloud and is read
 * from its end, so it is first brought to [place], a folder of its own; photos are taken out one at a time. They are
 * not encrypted there, so [close] deletes it all.
 */
class ZippedPhotos(
    private val place: File,
    private val worker: CoroutineDispatcher = Dispatchers.IO,
    private val open: () -> InputStream?,
) : PhotoFolder {
    override val unreadable get() = COPY_UNREADABLE

    @Volatile private var closed = false

    @Volatile private var zip: ZipFile? = null

    override suspend fun files(): List<SavedFile> =
        withContext(worker) {
            try {
                val copy = File(place, "copy.zip")
                bring(copy)
                val files = openZip(copy).entries().asSequence().filter { !it.isDirectory }
                files.map { SavedFile(it.name.substringAfterLast('/'), it.name) }.toList()
            } finally {
                // Closed while it was still arriving, so close() may have found only a part to delete.
                if (closed) place.deleteRecursively()
            }
        }

    /** Takes the photo at [address] out, in place of the one before it. */
    override suspend fun ready(address: String): String =
        withContext(worker) {
            val entry = zip?.getEntry(address) ?: throw IOException("Not in the copy")
            // Never named after the entry: a name in the file must not choose where it is written.
            val photo = File(place, "photo")
            zip?.getInputStream(entry)?.use { from -> photo.outputStream().use(from::copyTo) }
            photo.toURI().toString()
        }

    @Synchronized
    override fun close() {
        closed = true
        zip?.close()
        place.deleteRecursively()
    }

    private fun bring(copy: File) {
        place.mkdirs()
        val from = open() ?: throw IOException("No file at the picked place")
        from.use {
            copy.outputStream().use { to ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = from.read(buffer)
                    if (count < 0) break
                    if (closed) throw IOException("No longer needed")
                    to.write(buffer, 0, count)
                }
            }
        }
    }

    @Synchronized
    private fun openZip(copy: File): ZipFile {
        if (closed) throw IOException("No longer needed")
        return ZipFile(copy).also { zip = it }
    }
}
