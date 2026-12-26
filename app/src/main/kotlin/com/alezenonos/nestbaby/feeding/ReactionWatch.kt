package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryStore

/**
 * The [store], telling [onNoticed] of the foods a parent just noted a reaction to, once each has been saved, unless
 * they are among the [allergies] already.
 */
class ReactionWatch(
    private val store: EntryStore,
    private val allergies: () -> List<String>,
    private val onNoticed: (List<String>) -> Unit,
) : EntryStore by store {
    override fun add(entry: Entry) {
        store.add(entry)
        notice(entry, null)
    }

    override fun update(
        entry: Entry,
        by: String,
        original: Entry?,
    ) {
        val before = original ?: store.book.value.find(entry.id)
        store.update(entry, by, original)
        notice(entry, before)
    }

    private fun notice(
        saved: Entry,
        before: Entry?,
    ) {
        if (saved !is Entry.Solids) return
        val foods = saved.newReactions(before as? Entry.Solids, allergies())
        if (foods.isNotEmpty()) onNoticed(foods)
    }
}
