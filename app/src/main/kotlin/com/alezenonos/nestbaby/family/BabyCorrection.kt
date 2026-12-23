package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.logbook.FamilyWrites
import com.alezenonos.nestbaby.logbook.LogContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

private const val NEED_NAME = "Enter your baby's name."
private const val NEED_DATE = "Pick the birth date. It can't be in the future."

/** What keeps a baby's profile from being saved on [today], in words for the parent; null when nothing does. */
fun babyProblem(
    name: String,
    born: LocalDate?,
    today: LocalDate,
): String? =
    when {
        cleanBabyName(name) == null -> NEED_NAME
        born == null || born.isAfter(today) -> NEED_DATE
        else -> null
    }

/**
 * A parent correcting the baby's name and birth date. Saved on the phone first, like an entry, so it needs
 * no connection; the server lets only the family's parents change them.
 *
 * @param write saves what changed on the family's baby; null for a name or birth date that did not.
 */
class BabyCorrection(
    context: Flow<LogContext?>,
    scope: CoroutineScope,
    val today: () -> LocalDate,
    private val write: suspend (childId: String, name: String?, born: LocalDate?) -> Unit,
) {
    private val writes = FamilyWrites(context, scope)

    /**
     * Saves what differs from [before], the name and birth date the parent started from, so a correction the
     * other parent made meanwhile stays. False, saving nothing, when the profile has a [babyProblem].
     */
    fun save(
        before: Pair<String, LocalDate>,
        name: String,
        born: LocalDate,
    ): Boolean {
        if (babyProblem(name, born, today()) != null) return false
        val newName = name.trim().takeIf { it != before.first }
        val newBorn = born.takeIf { it != before.second }
        if (newName != null || newBorn != null) writes.write { write(it.childId, newName, newBorn) }
        return true
    }
}
