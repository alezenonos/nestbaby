package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.reminders.KeyValues
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** How many days a nappy photo stays before the app asks whether it can go, and before it asks again. */
const val OLD_PHOTO_DAYS = 30L

/** The nappies that have one of [photos], given by the id of what they are on, newest first. */
fun Logbook.nappiesWithPhoto(photos: Map<String, List<Photo>>): List<Entry.Nappy> =
    entries.filterIsInstance<Entry.Nappy>().filter { photos[it.id].orEmpty().isNotEmpty() }

/** Those of these nappies whose photo the parent is asked about [today]: none before [quietUntil]. */
fun List<Entry.Nappy>.toAskAbout(
    today: LocalDate,
    quietUntil: LocalDate?,
): List<Entry.Nappy> {
    if (quietUntil != null && today < quietUntil) return emptyList()
    return filter { it.at.toLocalDate() < today.minusDays(OLD_PHOTO_DAYS) }
}

/**
 * What to do with the photos of [nappy] as it is saved, when [saved] are the ones it had: a nappy that is not dirty
 * any more keeps none.
 */
fun PhotoDraft.on(
    nappy: Entry.Nappy,
    saved: List<Photo>,
): PhotoDraft = if (nappy.kind.isDirty) this else PhotoDraft(removed = saved.map { it.id }.toSet())

/** This phone's answer to whether old nappy photos can go. Not synced: each parent is asked on their own phone. */
class OldPhotos(
    private val store: KeyValues,
) {
    private val state = MutableStateFlow(store.get(QUIET_UNTIL)?.let(LocalDate::parse))

    /** The day the question may come back; null when the parent never put it off. */
    val quietUntil: StateFlow<LocalDate?> = state.asStateFlow()

    /** The parent keeps the photos: asks again in 30 days. */
    fun keep(today: LocalDate) {
        val until = today.plusDays(OLD_PHOTO_DAYS)
        store.put(QUIET_UNTIL, until.toString())
        state.value = until
    }

    /** Forgets the answer, as when the parent signs out. */
    fun clear() {
        store.clear()
        state.value = null
    }

    private companion object {
        const val QUIET_UNTIL = "quiet_until"
    }
}
