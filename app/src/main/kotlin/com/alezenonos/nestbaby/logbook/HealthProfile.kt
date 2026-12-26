package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The baby's allergies and conditions, kept in the phone's database and synced to the family. A guest's phone
 * only ever holds what the parents share. While [context] is null (nobody signed in, or no family yet) there
 * is nothing, and a change is kept until the family is known.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HealthProfile(
    private val table: HealthTable,
    context: Flow<LogContext?>,
    scope: CoroutineScope,
) {
    private val writes = FamilyWrites(context, scope)

    val items: StateFlow<List<HealthItem>> =
        writes.current
            .flatMapLatest { ctx ->
                if (ctx == null) {
                    flowOf(emptyList())
                } else {
                    table.rows(ctx.familyId, ctx.childId).map { rows -> rows.mapNotNull { it.toItem() } }
                }
            }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun add(item: HealthItem) = writes.write(item.id) { table.insert(item.toRow(it)) }

    /** Saves what differs in [item] from [original], as it was when the edit began. */
    fun update(
        item: HealthItem,
        original: HealthItem,
    ) {
        val before = original.columns()
        val changes = item.columns().filter { (column, value) -> value != before[column] }
        if (changes.isNotEmpty()) writes.write(item.id) { table.update(item.id, changes) }
    }

    /** Lets guests see all the allergies, or none. */
    fun shareAllergies(shared: Boolean) =
        items.value
            .filter { it.kind == HealthKind.ALLERGY }
            .forEach { update(it.copy(shared = shared), original = it) }

    fun delete(id: String) = writes.write(id) { table.delete(id) }
}
