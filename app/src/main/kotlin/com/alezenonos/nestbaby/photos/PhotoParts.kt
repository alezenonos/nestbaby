package com.alezenonos.nestbaby.photos

import kotlinx.coroutines.flow.Flow

/**
 * A photo's record as the phone's database keeps it. [keyId] is the family's key that [lockedKey], the
 * photo's own key, is locked with. [sourceName] is the file name it had in another app, if any. The server
 * sets the author and the time again when it saves the record, and [deliveredAt] once every parent has the
 * photo: from then on the store no longer has its files.
 */
data class PhotoRow(
    val id: String,
    val familyId: String,
    val memoryId: String,
    val keyId: String,
    val lockedKey: String,
    val authorId: String,
    val createdAt: String,
    val sourceName: String? = null,
    val deliveredAt: String? = null,
)

/** The phone's table of photo records. */
interface PhotoTable {
    /** Every record of [familyId], again after each change. */
    fun rows(familyId: String): Flow<List<PhotoRow>>

    /** The ids of all records on the phone now. */
    suspend fun ids(): Set<String>

    /** The same, or null when [familyId] is not on the phone any more: its log was cleared, not its photos. */
    suspend fun idsWhileIn(familyId: String): Set<String>?

    /** The ids of new records the server does not have yet; it takes no files for those. */
    suspend fun unsentIds(): Set<String>

    /** Waits until the memory is in the phone's database, for a photo must follow it; false if it never comes. */
    suspend fun awaitMemory(memoryId: String): Boolean

    suspend fun insert(row: PhotoRow)

    suspend fun delete(id: String)
}

/** The server could not be reached, or was too busy to answer: worth trying again later. */
class ServerUnreachable(
    cause: Throwable? = null,
) : Exception(cause)

/** The store of encrypted photo files and the families' keys. Every call throws [ServerUnreachable]. */
interface PhotoServer {
    /** The family's keys; null when the server refuses them. */
    suspend fun keys(familyId: String): List<FamilyKey>?

    /** Stores a file; true once it is there, also from an earlier try. */
    suspend fun upload(
        path: String,
        bytes: ByteArray,
    ): Boolean

    /** The file at [path], or null when it is not there. */
    suspend fun download(path: String): ByteArray?

    /** Says that this parent's phone has the photos [ids] in full; false when the server did not take it. */
    suspend fun received(ids: List<String>): Boolean
}

/** A picture made ready to keep: drawn again as two image files, without the place and other details. */
class Picture(
    val small: ByteArray,
    val full: ByteArray,
)

/** Reads the pictures the parent picked. */
interface PictureReader {
    /** Null when it cannot be read as a picture. */
    suspend fun read(address: String): Picture?

    suspend fun preview(address: String): ByteArray?
}

/** What [FamilyPhotos] works over: records, store, this phone's files and [owner], key storage and picked pictures. */
class PhotoParts(
    val table: PhotoTable,
    val server: PhotoServer,
    val files: PhotoFiles,
    val safe: KeySafe,
    val pictures: PictureReader,
    val owner: PhotosOwner,
)
