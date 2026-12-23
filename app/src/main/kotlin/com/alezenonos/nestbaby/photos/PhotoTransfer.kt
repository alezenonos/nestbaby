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

    /** Brings what is missing in this [size]; false when some of it is worth trying again later. */
    suspend fun fetchMissing(
        rows: List<PhotoRow>,
        size: PhotoSize,
    ): Boolean =
        rows
            .filter { it.deliveredAt == null && it.id !in files.here(size) }
            .map { fetch(it, size) }
            .all { it }

    /** Tells the server which photos of [rows] this phone has in full; false when some are left for later. */
    suspend fun confirm(
        family: LogContext,
        rows: List<PhotoRow>,
    ): Boolean {
        val whole = files.here(PhotoSize.FULL).intersect(files.here()) - files.waiting() - table.unsentIds()
        val new =
            rows
                .filter { it.deliveredAt == null && it.id in whole }
                .map { it.id }
                .filter { (family.authorId to it) !in confirmed }
        val told = new.isEmpty() || server.received(new)
        if (told) confirmed += new.map { family.authorId to it }
        return told
    }

    /**
     * Keeps [picture] as this phone's copy of [row]'s photo; false when it has no key for it, or no room. One that
     * was never handed over waits for another parent again.
     */
    fun keep(
        row: PhotoRow,
        picture: Picture,
        began: Int,
    ): Boolean {
        val key = photoKey(row) ?: return false
        // Noted first, so that it is never said to be handed over in between.
        val noted = row.deliveredAt != null || files.setWaiting(row.id, true)
        return noted &&
            listOf(PhotoSize.FULL to picture.full, PhotoSize.SMALL to picture.small).all { (size, bytes) ->
                files.save(row.id, size, PhotoLock.lock(bytes, key, size.nameFor(row.id)), began)
            }
    }

    /** The picture from this phone's own copy; null when there is none, or it does not open. */
    fun here(
        row: PhotoRow,
        size: PhotoSize,
    ): ByteArray? {
        val file = files.read(row.id, size) ?: return null
        return photoKey(row)?.let { PhotoLock.open(file, it, size.nameFor(row.id)) }
    }

    private fun photoKey(row: PhotoRow): ByteArray? {
        val familyKey = keys.withId(row.familyId, row.keyId) ?: return null
        return PhotoLock.openKey(row.lockedKey, familyKey.secret, row.id)
    }

    private fun path(
        row: PhotoRow,
        size: PhotoSize,
    ) = "${row.familyId}/${size.nameFor(row.id)}"
}
