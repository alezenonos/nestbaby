package com.alezenonos.nestbaby.photos

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import java.io.Serializable

/** The most photos a memory may have. The server holds it too: of two parents adding at once, the last is refused. */
const val PHOTO_LIMIT = 3

/**
 * A photo on the memory or the nappy with [recordId]. [here] is whether this phone has its small copy yet, and
 * [waiting] whether it was added on this phone for the other parent and is not in the store yet. [sourceName] is the
 * file name it had in another app, if any. [gone] is a photo this phone does not have and that will not arrive by
 * itself: only a saved copy has it.
 * [mine] is false for one the other parent added, whose phone reminds them of it.
 */
data class Photo(
    val id: String,
    val recordId: String,
    val here: Boolean = true,
    val waiting: Boolean = false,
    val sourceName: String? = null,
    val gone: Boolean = false,
    val mine: Boolean = true,
)

/** The family's photos, as the screens use them. */
interface PhotoStore {
    /** Every memory's and nappy's photos by its id, the one added first in front. */
    val photos: StateFlow<Map<String, List<Photo>>>

    /** The [photos], once the phone has read which there are: right after it starts they are still empty. */
    val all: suspend () -> Map<String, List<Photo>> get() = { photos.value }

    /** Whether a photo can be added now. Asked before the camera opens: a photo it takes has no other copy. */
    val canAdd: suspend () -> Boolean

    /** Adds the pictures at [picked], the addresses the phone's photo picker gave, to a memory being saved. */
    fun add(
        memoryId: String,
        picked: List<String>,
    )

    /** Adds the picture at [picked], taken in the app or from the phone, to a dirty nappy being saved. */
    fun addToNappy(
        entryId: String,
        picked: String,
    )

    /**
     * Adds a photo from a folder, or brings back the one it is a copy of; null once it is saved, else [NO_KEY_YET],
     * [NOT_ADDED] or [MEMORY_GONE].
     */
    suspend fun addSaved(photo: SavedPhoto): String?

    /** Removes the photos with these [ids] for both parents. */
    fun remove(ids: Set<String>)

    /** The picture as an image file, or null when it is not here and cannot be fetched now. */
    suspend fun picture(
        id: String,
        size: PhotoSize,
    ): ByteArray?

    /** How many bytes each full photo on this phone takes, by the photo's id, as they arrive. */
    val fullSizes: Flow<Map<String, Long>> get() = flowOf(emptyMap())

    /** A small picture of one just picked, before it is saved. */
    suspend fun preview(picked: String): ByteArray?

    /** Forgets a picture that is not going to be added: one taken in the app is deleted, others stay where they are. */
    fun drop(picked: String)
}

/** The changes to a memory's photos on its form, not saved yet: addresses [picked] and photos [removed] by id. */
data class PhotoDraft(
    val picked: List<String> = emptyList(),
    val removed: Set<String> = emptySet(),
) : Serializable {
    /** The [saved] photos still on the memory. */
    fun left(saved: List<Photo>): List<Photo> = saved.filterNot { it.id in removed }

    /** How many more photos fit. */
    fun room(saved: List<Photo>): Int = (PHOTO_LIMIT - left(saved).size - picked.size).coerceAtLeast(0)

    fun pick(
        more: List<String>,
        saved: List<Photo>,
    ): PhotoDraft = copy(picked = picked + (more - picked.toSet()).distinct().take(room(saved)))

    fun unpick(address: String): PhotoDraft = copy(picked = picked - address)

    fun remove(id: String): PhotoDraft = copy(removed = removed + id)

    private companion object {
        private const val serialVersionUID = 1L
    }
}
