package com.alezenonos.nestbaby.photos

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** The two copies of a photo: [fileName] is its name in the store, [longSide] its longest side in pixels. */
enum class PhotoSize(
    val fileName: String,
    val longSide: Int,
) {
    SMALL("small", SMALL_SIDE),
    FULL("full", FULL_SIDE),
    ;

    /** The name of this copy of the photo [id], which its encryption is tied to. */
    fun nameFor(id: String) = "$id/$fileName"
}

private const val SMALL_SIDE = 960

/** The size phones take photos at, up to 27 megapixels. Larger ones would not fit in the memory of many phones. */
private const val FULL_SIDE = 6000

/**
 * The phone's copies of the family's photos in [folder], encrypted as they are in the store, which of them
 * still wait to upload, and the family's keys, already encrypted by the caller.
 *
 * @param onCleared forgets what else is known of the photos, once they are all removed.
 * @param hasRoom whether a file with this name can still be written; tests answer no for a full phone.
 */
class PhotoFiles(
    private val folder: File,
    private val onCleared: () -> Unit = {},
    hasRoom: (String) -> Boolean = { true },
) {
    private val disk = WholeFiles(folder, hasRoom)
    private val counter = MutableStateFlow(0)

    /** Goes up with every change to the files. */
    val changes: StateFlow<Int> = counter.asStateFlow()

    /** Goes up when everything is cleared; saving with an older one does nothing. */
    @Volatile var turn = 0
        private set

    @Synchronized
    fun read(
        id: String,
        size: PhotoSize,
    ): ByteArray? = disk.read("$id.${size.fileName}")

    /** False when the phone is full, or cleared since [began]: then the bytes are of a family no longer here. */
    @Synchronized
    fun save(
        id: String,
        size: PhotoSize,
        bytes: ByteArray,
        began: Int = turn,
    ): Boolean = write("$id.${size.fileName}", bytes, began)

    /** The photos whose copy of this [size] is on this phone. */
    fun here(size: PhotoSize = PhotoSize.SMALL): Set<String> = idsWith(size.fileName)

    /** How many bytes each full photo on this phone takes. */
    val fullSizes: Map<String, Long>
        get() {
            val full = PhotoSize.FULL
            return here(full).associateWith { File(folder, "$it.${full.fileName}").length() }
        }

    /** The photos added on this phone whose files are not in the store yet. */
    fun waiting(): Set<String> = idsWith(WAITING)

    /** Marks whether the photo still waits to upload; false when the phone is too full to say so. */
    @Synchronized
    fun setWaiting(
        id: String,
        waiting: Boolean,
    ): Boolean {
        val name = "$id.$WAITING"
        val done = if (waiting) write(name, ByteArray(0), turn) else File(folder, name).delete()
        counter.update { it + 1 }
        return done
    }

    /** Removes the files of every photo not in [ids]. */
    @Synchronized
    fun keepOnly(ids: Set<String>) {
        val gone = disk.names().filter { it != KEYS && it.substringBefore('.') !in ids }
        gone.forEach { File(folder, it).delete() }
        if (gone.isNotEmpty()) counter.update { it + 1 }
    }

    @Synchronized
    fun keys(): ByteArray? = disk.read(KEYS)

    @Synchronized
    fun saveKeys(
        bytes: ByteArray,
        began: Int = turn,
    ): Boolean = write(KEYS, bytes, began)

    /** Removes everything: the parent signed out or is no longer in the family. */
    @Synchronized
    fun clear() {
        turn++
        folder.deleteRecursively()
        onCleared()
        counter.update { it + 1 }
    }

    private fun write(
        name: String,
        bytes: ByteArray,
        began: Int,
    ): Boolean {
        if (began != turn) return false
        val done = disk.write(name, bytes)
        counter.update { it + 1 }
        return done
    }

    private fun idsWith(ending: String): Set<String> =
        disk
            .names()
            .filter { it.endsWith(".$ending") }
            .map { it.substringBefore('.') }
            .toSet()

    private companion object {
        const val WAITING = "waiting"
        const val KEYS = "keys"
    }
}

/** The files of [folder], each there whole or not at all. */
internal class WholeFiles(
    private val folder: File,
    private val hasRoom: (String) -> Boolean,
) {
    fun names(): List<String> = folder.list()?.toList().orEmpty()

    fun read(name: String): ByteArray? = File(folder, name).takeIf { it.isFile }?.readBytes()

    /** Written beside and then renamed; false when that fails, on a full phone. */
    fun write(
        name: String,
        bytes: ByteArray,
    ): Boolean {
        if (!hasRoom(name)) return false
        folder.mkdirs()
        val part = File(folder, "$name$PART")
        return try {
            FileOutputStream(part).use { file ->
                file.write(bytes)
                // On the disk before the rename, or a power cut could leave an empty file under the name.
                file.fd.sync()
            }
            part.renameTo(File(folder, name))
        } catch (_: IOException) {
            false
        }
    }

    private companion object {
        const val PART = ".part"
    }
}
