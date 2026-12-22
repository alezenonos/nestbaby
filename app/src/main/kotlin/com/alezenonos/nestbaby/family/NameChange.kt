package com.alezenonos.nestbaby.family

import com.alezenonos.nestbaby.account.cleanName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

private const val NAME_LENGTH = "Enter a name of 1 to 50 characters."

/** Whether the person is editing their own name, the line under the field, and whether the server is being asked. */
data class NameChangeState(
    val editing: Boolean = false,
    val message: String? = null,
    val busy: Boolean = false,
)

/**
 * A parent or guest changing their own display name (accounts and family design). Nothing is
 * changed on the phone: the new name shows, here and on the parents' phones, when the next sync
 * brings it. Entries hold who logged them, not a name, so earlier ones show the new name too.
 *
 * @param scope where the server is asked; it outlives a screen rotation.
 * @param send saves the name on the server.
 */
class NameChange(
    private val scope: CoroutineScope,
    private val send: suspend (name: String) -> FamilyResult,
) {
    private val states = MutableStateFlow(NameChangeState())
    val state: StateFlow<NameChangeState> = states

    // Counts saves and sign-outs, so an answer asked for before a sign-out is not written after it.
    private val turn = AtomicInteger()

    fun edit() {
        states.value = NameChangeState(editing = true)
    }

    /** Closes the edit; not while the server is asked, when the name may already be saved. */
    fun cancel() {
        if (!states.value.busy) states.value = NameChangeState()
    }

    /** Saves [name] and closes the edit, or says why not and leaves it open. */
    fun save(name: String) {
        if (states.value.busy) return
        val clean = cleanName(name)
        if (clean == null) {
            states.update { it.copy(message = NAME_LENGTH) }
            return
        }
        val mine = turn.incrementAndGet()
        states.value = NameChangeState(editing = true, busy = true)
        scope.launch {
            val message = messageFor(send(clean))
            if (turn.get() == mine) states.value = NameChangeState(editing = message != null, message = message)
        }
    }

    /** Closes the edit and drops any answer still to come, for the next person to sign in on this phone. */
    fun forget() {
        turn.incrementAndGet()
        states.value = NameChangeState()
    }
}
