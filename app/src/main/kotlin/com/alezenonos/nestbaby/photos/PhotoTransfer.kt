package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Moves encrypted files between this phone and the store, and brings the family's [keys]. Every call that
 * asks the server throws [ServerUnreachable].
 */
internal class PhotoTransfer(
    parts: PhotoParts,
    private val keys: PhotoKeys,
) {
    private val table = parts.table
    private val server = parts.server
    private val files = parts.files

    // Whose keys were last asked for: asked again when the family's members change, as its key may have.
    private var keysFor: LogContext? = null

    // Files in the store that do not open: they never change there, so they are not downloaded again.
    private val unreadable = ConcurrentHashMap.newKeySet<String>()

    // What the server was told this phone has, with who was signed in. Told again after a restart, which is harmless.
    private val confirmed = ConcurrentHashMap.newKeySet<Pair<String, String>>()

    suspend fun askKeys(family: LogContext) {
        val began = files.turn
        server.keys(family.familyId)?.let { keys.save(family.familyId, it, began) }
        keysFor = family
    }

    /** Asks for the keys when [family] has changed or a photo of [rows] needs one this phone does not have. */
    suspend fun refreshKeys(
        family: LogContext,
        rows: List<PhotoRow>,
    ) {
        val newKey = rows.any { keys.withId(it.familyId, it.keyId) == null }
        if (family != keysFor || newKey || keys.inUse(family.familyId) == null) askKeys(family)
    }

    /** Uploads the files of waiting photos whose record the server has; false when some are left for later. */
    suspend fun sendWaiting(rows: List<PhotoRow>): Boolean {
        val unsent = table.unsentIds()
        val waiting = files.waiting()
        return rows
            .filter { it.id in waiting }
            .map { row ->
                val stored = row.id !in unsent && PhotoSize.entries.all { send(row, it) }
                if (stored) files.setWaiting(row.id, false)
                stored
            }.all { it }
    }

    private suspend fun send(
        row: PhotoRow,
        size: PhotoSize,
    ): Boolean = files.read(row.id, size)?.let { server.upload(path(row, size), it) } == true

    /** Brings a file to this phone; false when it is worth trying again later. */
    suspend fun fetch(
        row: PhotoRow,
        size: PhotoSize,
    ): Boolean {
        val began = files.turn
        val path = path(row, size)
        val key = photoKey(row)
        val file = if (key == null || path in unreadable) null else server.download(path)
        return when {
            path in unreadable -> true
            key == null || file == null -> false
            PhotoLock.open(file, key, size.nameFor(row.id)) == null -> unreadable.add(path)
            else -> files.save(row.id, size, file, began)
        }
    }

    /** Brings what is missing or damaged in this [size]; false when some of it is worth trying again later. */
    suspend fun fetchMissing(
        family: LogContext,
        rows: List<PhotoRow>,
        size: PhotoSize,
    ): Boolean =
        rows
            .filter { it.deliveredAt == null }
            .filter { it.id !in files.here(size) || (toConfirm(family, it) && here(it, size) == null) }
            .map { fetch(it, size) }
            .all { it }

    /** Tells the server which photos of [rows] this phone has in full; false when some are left for later. */
    suspend fun confirm(
        family: LogContext,
        rows: List<PhotoRow>,
    ): Boolean {
        val unsent = table.unsentIds()
        val new =
            rows
                .filter { it.id !in unsent && toConfirm(family, it) }
                .filter { row -> PhotoSize.entries.all { here(row, it) != null } }
                .map { it.id }
        val told = new.isEmpty() || server.received(new)
        if (told) confirmed += new.map { family.authorId to it }
        return told
    }

    private fun toConfirm(
        family: LogContext,
        row: PhotoRow,
    ) = row.deliveredAt == null && (family.authorId to row.id) !in confirmed && row.id !in files.waiting()

    /** The picture from this phone's own copy; null when there is none, or it does not open. */
    fun here(
        row: PhotoRow,
        size: PhotoSize,
    ): ByteArray? {
        val file = files.read(row.id, size) ?: return null
        return photoKey(row)?.let { PhotoLock.open(file, it, size.nameFor(row.id)) }
    }

    /** The key that [row]'s files are locked with; null while this phone does not have the family's key for it. */
    fun photoKey(row: PhotoRow): ByteArray? {
        val familyKey = keys.withId(row.familyId, row.keyId) ?: return null
        return PhotoLock.openKey(row.lockedKey, familyKey.secret, row.id)
    }

    private fun path(
        row: PhotoRow,
        size: PhotoSize,
    ) = "${row.familyId}/${size.nameFor(row.id)}"
}
