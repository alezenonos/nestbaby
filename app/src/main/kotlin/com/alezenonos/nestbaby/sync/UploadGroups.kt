package com.alezenonos.nestbaby.sync

/**
 * [changes] in the order they were made, in groups to send one at a time: neighbours with the same
 * [table] go together, at most [size] of them. A change without one (an edit or a delete) goes alone.
 */
fun <T> uploadGroups(
    changes: List<T>,
    size: Int,
    table: (T) -> String?,
): List<List<T>> {
    val groups = mutableListOf<MutableList<T>>()
    changes.forEach { change ->
        val last = groups.lastOrNull()
        val name = table(change)
        val joins = name != null && last?.let { it.size < size && table(it.first()) == name } == true
        if (joins) last += change else groups += mutableListOf(change)
    }
    return groups
}

/**
 * Sends [rows] together with [send], which answers the error code when the server refuses them for good
 * and throws when trying later may help. Refused rows are sent again in halves until only the bad ones
 * are left; those are returned with their code.
 */
suspend fun <T> sendDroppingRefused(
    rows: List<T>,
    send: suspend (List<T>) -> String?,
): List<Pair<T, String>> {
    val code = send(rows)
    val half = rows.size / 2
    return when {
        code == null -> emptyList()
        rows.size == 1 -> listOf(rows.single() to code)
        else -> sendDroppingRefused(rows.take(half), send) + sendDroppingRefused(rows.drop(half), send)
    }
}
