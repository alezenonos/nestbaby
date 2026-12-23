package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.UUID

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
        photo: SavedPhoto,
    ): String? {
        val began = files.turn
        val familyKey = keys.inUse(family.familyId) ?: askedKey(family)
        val picture = familyKey?.let { parts.pictures.read(photo.address) }
        return when {
            familyKey == null -> NO_KEY_YET
            picture == null -> NOT_ADDED
            !table.awaitMemory(photo.memoryId) -> MEMORY_GONE
            save(Adding(family, photo, familyKey, began), picture) -> null
            // Signed out meanwhile: nobody to tell.
            else -> NOT_ADDED.takeIf { began == files.turn }
        }
    }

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
            picture == null || !transfer.keep(row, picture, began) -> NOT_ADDED
            else -> null
        }
    }

    /** Removes the files of photos that have no record any more. */
    suspend fun tidy() = saving.withLock { files.keepOnly(table.ids()) }

    private suspend fun askedKey(family: LogContext): FamilyKey? {
        attempt(Unit) { transfer.askKeys(family) }
        return keys.inUse(family.familyId)
    }

    private class Adding(
        val family: LogContext,
        val photo: SavedPhoto,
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
                    ),
                )
            }
            whole
        }
}
