package com.alezenonos.nestbaby.reports

import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryStore
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.MemoryStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/** [entry] was logged on this phone. */
fun Reports.saved(entry: Entry) = count { it.saved(entry) }

/** The parent used [part]. */
fun Reports.used(part: Part) = count { it.used(part) }

/** [part]'s form was closed without saving. */
fun Reports.left(part: Part) = count { it.left(part) }

/** [store], with each entry logged on this phone counted for the usage summary. */
class CountedEntries(
    private val store: EntryStore,
    private val reports: Reports,
) : EntryStore by store {
    override fun add(entry: Entry) {
        store.add(entry)
        reports.saved(entry)
    }

    override fun switchSide(
        ended: Entry.Breastfeed,
        by: String,
        original: Entry.Breastfeed,
        next: Entry.Breastfeed,
    ) {
        store.switchSide(ended, by, original, next)
        reports.saved(next)
    }
}

/** [store], with writing a memory on this phone noted for the usage summary. */
class CountedMemories(
    private val store: MemoryStore,
    private val reports: Reports,
) : MemoryStore by store {
    override fun add(memory: Memory) {
        store.add(memory)
        reports.used(Part.MEMORIES)
    }
}

/**
 * Whether a parent (true) or a guest (false) is signed in, each time that changes; told again after a
 * sign-out, which forgot the last answer.
 */
fun Flow<LogContext?>.parents(): Flow<Boolean> =
    map { (it as? FamilyView)?.isGuest?.not() }
        .distinctUntilChanged()
        .filterNotNull()
