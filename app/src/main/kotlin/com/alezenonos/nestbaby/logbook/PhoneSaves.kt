package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** How many changes this phone could not save; [told] goes up each time the parent should hear of it. */
data class UnsavedChanges(
    val count: Int = 0,
    val told: Int = 0,
)

/**
 * The parent's changes on their way into the phone's database, over every [FamilyWrites] whose scope holds
 * this. One the database refuses (a full phone, say) is kept until it is saved, the parent signs out or the
 * app closes, so a form that has closed never loses it in silence.
 */
class PhoneSaves : AbstractCoroutineContextElement(PhoneSaves) {
    companion object Key : CoroutineContext.Key<PhoneSaves>

    private val queues = CopyOnWriteArrayList<KeptChanges>()
    private val underWay = MutableStateFlow(0)
    private val state = MutableStateFlow(UnsavedChanges())
    val unsaved: StateFlow<UnsavedChanges> = state.asStateFlow()

    /** Waits for the changes on their way, then says how many could not be saved. */
    suspend fun settled(): Int {
        underWay.first { it == 0 }
        return unsaved.value.count
    }

    /** Tries again to save what could not be saved. */
    fun retry() = queues.forEach(KeptChanges::retry)

    /** Drops what could not be saved, for the next person to sign in on this phone. */
    fun forget() = queues.forEach(KeptChanges::forget)

    internal fun follow(queue: KeptChanges) {
        queues += queue
    }

    internal fun began() = underWay.update { it + 1 }

    internal fun ended() = underWay.update { it - 1 }

    /** [more] changes are kept than before (fewer when negative); [tell] when the parent should hear of it. */
    internal fun kept(
        more: Int,
        tell: Boolean,
    ) = state.update { UnsavedChanges(it.count + more, if (tell) it.told + 1 else it.told) }
}

/** What one queue of changes keeps because it could not be saved. */
internal interface KeptChanges {
    fun retry()

    fun forget()
}

/** What the parent reads when [count] changes could not be saved on this phone. */
fun notSavedText(count: Int): String {
    val (last, lost) = if (count == 1) "change" to "change is" else "$count changes" to "changes are"
    return "This phone couldn't save your last $last. Its storage may be full. Free some space, then try again. " +
        "Keep the app open until then, or the $lost lost."
}
