package com.alezenonos.nestbaby.logbook

import com.alezenonos.nestbaby.reports.HandledFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Changes to the phone's database for the signed-in family, saved one at a time in the order they were
 * made. A change made while nobody is signed in is ignored; one made before signing out, or before
 * moving to another family, is dropped rather than saved there; one that fails does not stop the rest.
 */
internal class FamilyWrites(
    context: Flow<LogContext?>,
    scope: CoroutineScope,
) {
    /**
     * The signed-in family. One that is already known is used at once, so a change made before [scope]
     * first runs is kept.
     */
    val current: StateFlow<LogContext?> =
        context as? StateFlow<LogContext?> ?: context.stateIn(scope, SharingStarted.Eagerly, null)

    private val writes = Channel<Write>(Channel.UNLIMITED)

    init {
        scope.launch { for (write in writes) save(write) }
    }

    fun write(change: suspend (LogContext) -> Unit) {
        val ctx = current.value ?: return
        writes.trySend(Write(ctx, change))
    }

    private suspend fun save(write: Write) {
        val now = current.value
        if (now?.familyId != write.context.familyId || now.authorId != write.context.authorId) return
        try {
            write.change(write.context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
        ) {
            HandledFailures.tell(failed)
            // The phone's own database refused it (full, or closed while signing out): what is on show
            // stays as it is, and the changes after it are still saved.
        }
    }

    private class Write(
        val context: LogContext,
        val change: suspend (LogContext) -> Unit,
    )
}
