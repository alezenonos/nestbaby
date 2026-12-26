package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Where logged entries are kept. Screens read [book] and change entries only through this, so the
 * phone's database can take the place of the in-memory store without the screens changing.
 */
interface EntryStore {
    /** Every entry, newest first, updated after each change. */
    val book: StateFlow<Logbook>

    /** Saves a new [entry]. */
    fun add(entry: Entry)

    /**
     * Saves [entry] over the one with the same id, recording [by] as who changed it. [original] is the
     * entry as the edit began, when known: a store that keeps fields apart saves only those that differ
     * from it, so a change the other parent made meanwhile to another field is kept.
     */
    fun update(
        entry: Entry,
        by: String,
        original: Entry? = null,
    )

    /**
     * Saves the side [ended] over [original], as [by], and the side [next] that follows it, together: never
     * one without the other. Neither when that side is no longer running, as when the other parent has just ended
     * or deleted it.
     */
    fun switchSide(
        ended: Entry.Breastfeed,
        by: String,
        original: Entry.Breastfeed,
        next: Entry.Breastfeed,
    )

    /** Deletes the entry with [id]. */
    fun delete(id: String)
}

/** An [EntryStore] held in memory only: nothing survives closing the app. */
class InMemoryEntryStore(
    initial: Logbook,
) : EntryStore {
    private val state = MutableStateFlow(initial)
    override val book: StateFlow<Logbook> = state.asStateFlow()

    override fun add(entry: Entry) = state.update { it.add(entry) }

    override fun update(
        entry: Entry,
        by: String,
        original: Entry?,
    ) = state.update { it.replace(entry.changed(by)) }

    override fun switchSide(
        ended: Entry.Breastfeed,
        by: String,
        original: Entry.Breastfeed,
        next: Entry.Breastfeed,
    ) = state.update { if (it.isRunning(ended.id)) it.replace(ended.changed(by)).add(next) else it }

    override fun delete(id: String) = state.update { it.remove(id) }
}
