package com.alezenonos.nestbaby.logbook

import com.alezenonos.nestbaby.reports.HandledFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Changes to the phone's database for the signed-in family, saved one at a time in the order they were
 * made. A change made before the family is known waits up to [FAMILY_WAIT] for it: the screens appear once
 * the phone knows the family, and this learns it a moment later. Still unknown by then (nobody signed in),
 * the change is ignored. One made before signing out, or before moving to another family, is dropped
 * rather than saved there; one that fails does not stop the rest.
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
        writes.trySend(Write(current.value, change))
    }

    private suspend fun save(write: Write) {
        val context = write.context ?: withTimeoutOrNull(FAMILY_WAIT) { current.filterNotNull().first() } ?: return
        val now = current.value
        if (now?.familyId != context.familyId || now.authorId != context.authorId) return
        try {
            write.change(context)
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
        // Null when made before the family was known.
        val context: LogContext?,
        val change: suspend (LogContext) -> Unit,
    )

    private companion object {
        val FAMILY_WAIT = 2.seconds
    }
}
