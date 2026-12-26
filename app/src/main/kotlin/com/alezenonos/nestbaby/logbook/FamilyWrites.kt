package com.alezenonos.nestbaby.logbook

import com.alezenonos.nestbaby.reports.HandledFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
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
 * the phone knows the family, and this learns it a moment later. One that fails, or whose family is still not
 * known by then, is kept, counted in the scope's [PhoneSaves] and tried again before the next change and once
 * the family is known; it holds up only later changes about the same entry. One made before signing out
 * ([forget]), or before moving to another family, is dropped rather than saved there.
 */
internal class FamilyWrites(
    context: Flow<LogContext?>,
    private val scope: CoroutineScope,
) : KeptChanges {
    /**
     * The signed-in family. One that is already known is used at once, so a change made before [scope]
     * first runs is kept.
     */
    val current: StateFlow<LogContext?> =
        context as? StateFlow<LogContext?> ?: context.stateIn(scope, SharingStarted.Eagerly, null)

    private val saves = scope.coroutineContext[PhoneSaves] ?: PhoneSaves()
    private val jobs = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    // What could not be saved, oldest first. Only the jobs, which run one at a time, use it.
    private val kept = mutableListOf<Write>()

    // Goes up at each sign-out, so a change still waiting for a family is not saved in the next person's.
    @Volatile private var signOuts = 0

    init {
        saves.follow(this)
        scope.launch {
            for (job in jobs) {
                try {
                    job()
                } finally {
                    saves.ended()
                }
            }
        }
        scope.launch { current.filterNotNull().collect { run { saveAll(kept.toList(), tellIf = { false }) } } }
    }

    /** Saves [change]; [about] are the ids of what it changes. Changes that name none keep their order. */
    fun write(
        vararg about: String,
        change: suspend (LogContext) -> Unit,
    ) {
        // The wait starts now, not once the changes queued before this one are done waiting.
        val family =
            current.value?.let { CompletableDeferred<LogContext?>(it) }
                ?: scope.async { withTimeoutOrNull(FAMILY_WAIT) { current.filterNotNull().first() } }
        val write = Write(family, signOuts, about.toSet().ifEmpty { setOf(UNNAMED) }, change)
        run { saveAll(kept + write, tellIf = { write in kept }) }
    }

    override fun retry() = run { saveAll(kept.toList(), tellIf = kept::isNotEmpty) }

    override fun forget() {
        signOuts++
        run { saveAll(emptyList(), tellIf = { false }) }
    }

    private fun run(job: suspend () -> Unit) {
        saves.began()
        jobs.trySend(job)
    }

    /** Saves [changes] in order, keeping those that cannot be saved and those about the same thing as one kept. */
    private suspend fun saveAll(
        changes: List<Write>,
        tellIf: () -> Boolean,
    ) {
        val before = kept.size
        kept.clear()
        changes.forEach { write ->
            val held = kept.any { earlier -> earlier.about.any(write.about::contains) }
            if (held || !save(write)) kept += write
        }
        saves.kept(kept.size - before, tellIf())
    }

    /**
     * Whether [write] is done with: saved, or dropped with the sign-in or the family it was made in. Not while the
     * family is unknown, which also happens for a moment to a family that was known.
     */
    private suspend fun save(write: Write): Boolean {
        val made = write.context.await()
        val now = current.value
        return when {
            write.signOuts != signOuts -> true
            now == null -> false
            else -> {
                val context = made ?: now
                val moved = now.familyId != context.familyId || now.authorId != context.authorId
                moved || saved(write, context)
            }
        }
    }

    private suspend fun saved(
        write: Write,
        context: LogContext,
    ): Boolean =
        try {
            write.change(context)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
        ) {
            HandledFailures.tell(failed)
            false
        }

    private class Write(
        // The family when the change was made, or once it became known within the wait; null if it did not.
        val context: Deferred<LogContext?>,
        val signOuts: Int,
        val about: Set<String>,
        val change: suspend (LogContext) -> Unit,
    )

    private companion object {
        val FAMILY_WAIT = 2.seconds
        const val UNNAMED = ""
    }
}
