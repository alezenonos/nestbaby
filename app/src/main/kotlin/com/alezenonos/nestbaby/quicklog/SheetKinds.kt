package com.alezenonos.nestbaby.quicklog

import com.alezenonos.nestbaby.reminders.KeyValues
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The kinds this phone's + sheet leaves out because its parent does not track them. Nothing is hidden at
 * first. It hides buttons only: entries, counts and reminders stay as they are. Not synced to the server.
 */
class SheetKinds(
    private val store: KeyValues,
) {
    private val state = MutableStateFlow(load())

    /** The kinds switched off. */
    val hidden: StateFlow<Set<LogKind>> = state.asStateFlow()

    /** Shows [kind] on the sheet again ([on]) or hides it. */
    fun turn(
        kind: LogKind,
        on: Boolean,
    ) {
        val hidden = if (on) state.value - kind else state.value + kind
        store.put(HIDDEN, hidden.joinToString(SEPARATOR) { it.name })
        state.value = hidden
    }

    /** Shows everything again, as when the parent signs out. */
    fun clear() {
        store.clear()
        state.value = emptySet()
    }

    private fun load(): Set<LogKind> {
        val names = store.get(HIDDEN).orEmpty().split(SEPARATOR)
        return LogKind.entries.filter { it.name in names }.toSet()
    }

    private companion object {
        const val HIDDEN = "hidden_kinds"
        const val SEPARATOR = ","
    }
}

/** Whether [kind] can be switched off: not when every other kind [offered] is [hidden] already. */
fun canTurnOff(
    kind: LogKind,
    offered: Collection<LogKind>,
    hidden: Set<LogKind>,
): Boolean = offered.any { it != kind && it !in hidden }
