package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.reminders.KeyValues
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** How long the reminder stays away after a copy or "Not now". */
private const val QUIET_DAYS = 7L

/** The [ids] of the photos in the last copy, and the first day the reminder may show again. */
data class CopiedPhotos(
    val ids: Set<String> = emptySet(),
    val quietUntil: LocalDate? = null,
) {
    /**
     * How many of the [photos] this phone should still save: those it has in [full] that this parent added. The
     * other parent's phone counts theirs, so nobody is asked twice about one photo.
     */
    fun missing(
        photos: List<Photo>,
        full: Set<String>,
    ): Int = photos.count { it.mine && it.id in full && it.id !in ids }

    /** Whether the reminder may show [today]. */
    fun due(today: LocalDate): Boolean = quietUntil == null || !today.isBefore(quietUntil)
}

/**
 * What this phone remembers about saved copies, so it can remind the parent of photos that are in none. Not
 * synced to the server: a copy is a file one parent put somewhere.
 */
class CopyRecord(
    private val store: KeyValues,
) {
    private val kept = MutableStateFlow(load())
    val state: StateFlow<CopiedPhotos> = kept.asStateFlow()

    /** A copy with the photos [ids] left this phone [today]. It takes the place of the one before. */
    fun saved(
        ids: Collection<String>,
        today: LocalDate,
    ) = keep(CopiedPhotos(ids.toSet(), today.plusDays(QUIET_DAYS)))

    /** Not now: the reminder is back in a week. */
    fun later(today: LocalDate) = keep(kept.value.copy(quietUntil = today.plusDays(QUIET_DAYS)))

    /** Forgets it all, as when the photos leave this phone. */
    fun clear() {
        store.clear()
        kept.value = CopiedPhotos()
    }

    private fun keep(next: CopiedPhotos) {
        store.put(IDS, next.ids.joinToString(SEPARATOR))
        store.put(QUIET, next.quietUntil.toString())
        kept.value = next
    }

    private fun load(): CopiedPhotos {
        val ids = store.get(IDS).orEmpty().split(SEPARATOR)
        return CopiedPhotos(ids.filter { it.isNotEmpty() }.toSet(), dateOrNull(store.get(QUIET).orEmpty()))
    }

    private fun dateOrNull(text: String): LocalDate? =
        try {
            LocalDate.parse(text)
        } catch (_: DateTimeParseException) {
            null
        }

    private companion object {
        const val IDS = "copied_photos"
        const val QUIET = "quiet_until"
        const val SEPARATOR = ","
    }
}
