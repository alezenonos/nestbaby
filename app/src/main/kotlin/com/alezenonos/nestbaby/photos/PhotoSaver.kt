package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.UUID

/** The picture at [address] to add to a memory or an entry; [name] is the file name it had in another app. */
internal class NewPhoto(
    val address: String,
    val name: String? = null,
    val memoryId: String? = null,
    val entryId: String? = null,
)

/** Puts pictures on this phone, encrypted: new photos with their record, and copies of ones the family has. */
internal class PhotoSaver(
    private val parts: PhotoParts,
    private val keys: PhotoKeys,
    private val transfer: PhotoTransfer,
    private val now: () -> Instant,
) {
    private val table = parts.table
    private val files = parts.files

    // Held while a photo's files and record are saved together, so the clean-up never sees one without the other.
    private val saving = Mutex()

    /** Adds one picture; what to tell the parent when that cannot be done, else null. */
    suspend fun add(
        family: LogContext,
        photo: NewPhoto,
    ): String? {
        val began = files.turn
        val familyKey = keyFor(family)
        val picture = familyKey?.let { parts.pictures.read(photo.address) }
        return when {
            familyKey == null -> NO_KEY_YET
            picture == null -> NOT_ADDED
            !hasItsRecord(photo) -> MEMORY_GONE
            save(Adding(family, photo, familyKey, began), picture) -> null
            // Signed out meanwhile: nobody to tell.
            else -> NOT_ADDED.takeIf { began == files.turn }
        }
    }

    private suspend fun hasItsRecord(photo: NewPhoto) =
        photo.memoryId?.let { table.awaitMemory(it) } ?: photo.entryId?.let { table.awaitEntry(it) } ?: false

    /** Makes the picture at [address] this phone's copy of [row]'s photo; what to say when it cannot, else null. */
    suspend fun bringBack(
        family: LogContext,
        row: PhotoRow,
        address: String,
    ): String? {
        val began = files.turn
        if (keys.withId(row.familyId, row.keyId) == null) attempt(Unit) { transfer.askKeys(family) }
        val picture = parts.pictures.read(address)
        return when {
            keys.withId(row.familyId, row.keyId) == null -> NO_KEY_YET
            picture == null || !keep(row, picture, began) -> NOT_ADDED
            else -> null
        }
    }

    /**
     * Keeps [picture] as this phone's copy of [row]'s photo; false when it has no key for it, or no room. One that
     * was never handed over waits for another parent again.
     */
    private fun keep(
        row: PhotoRow,
        picture: Picture,
        began: Int,
    ): Boolean {
        val key = transfer.photoKey(row) ?: return false
        // Noted first, so that it is never said to be handed over in between.
        val noted = row.deliveredAt != null || files.setWaiting(row.id, true)
        return noted &&
            listOf(PhotoSize.FULL to picture.full, PhotoSize.SMALL to picture.small).all { (size, bytes) ->
                files.save(row.id, size, PhotoLock.lock(bytes, key, size.nameFor(row.id)), began)
            }
    }

    /** Removes the files of photos that have no record any more, while [family] is on the phone. */
    suspend fun tidy(family: LogContext) = saving.withLock { table.idsWhileIn(family.familyId)?.let(files::keepOnly) }

    /** The key new photos of [family] are locked with, asked for when this phone has none; null without signal. */
    suspend fun keyFor(family: LogContext): FamilyKey? {
        keys.inUse(family.familyId)?.let { return it }
        attempt(Unit) { transfer.askKeys(family) }
        return keys.inUse(family.familyId)
    }

    private class Adding(
        val family: LogContext,
        val photo: NewPhoto,
        val familyKey: FamilyKey,
        val began: Int,
    )

    private suspend fun save(
        adding: Adding,
        picture: Picture,
    ): Boolean =
        saving.withLock {
            val id = UUID.randomUUID().toString()
            val key = PhotoLock.newKey()
            val family = adding.family
            val copies = listOf(PhotoSize.SMALL to picture.small, PhotoSize.FULL to picture.full)
            val whole =
                copies.all { (size, bytes) ->
                    files.save(id, size, PhotoLock.lock(bytes, key, size.nameFor(id)), adding.began)
                } &&
                    files.setWaiting(id, true)
            if (whole) {
                val locked = PhotoLock.lockKey(key, adding.familyKey.secret, id)
                table.insert(
                    PhotoRow(
                        id = id,
                        familyId = family.familyId,
                        memoryId = adding.photo.memoryId,
                        keyId = adding.familyKey.id,
                        lockedKey = locked,
                        authorId = family.authorId,
                        createdAt = now().toString(),
                        sourceName = adding.photo.name,
                        entryId = adding.photo.entryId,
                    ),
                )
            }
            whole
        }
}
