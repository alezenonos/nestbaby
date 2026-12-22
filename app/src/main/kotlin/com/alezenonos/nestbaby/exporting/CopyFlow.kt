package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.logbook.EntryTable
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryTable
import com.alezenonos.nestbaby.logbook.sameAs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.time.LocalDate

const val NOT_COPIED = "The copy couldn't be saved there. You can try again, or pick another place."
const val NOT_REPLACED =
    "The copy couldn't be saved there, and the file in that place may be damaged. Save a new copy somewhere else."

/** The file the parent picked on the phone's save screen, which makes it, empty, before the app has it. */
interface CopyPlace {
    /** Whether it holds nothing yet; false also when the phone cannot tell. */
    suspend fun isNew(): Boolean

    /** Replaces whatever is in it with [bytes]. */
    suspend fun write(bytes: ByteArray)

    suspend fun delete()
}

/** Where the parent is in saving a copy. */
sealed interface CopyState {
    /** Nothing saved yet, or the last try failed, which [message] says. */
    data class Ready(
        val message: String? = null,
    ) : CopyState

    data object Saving : CopyState

    data class Done(
        val records: Int,
        val on: LocalDate,
    ) : CopyState
}

/**
 * Saves a copy of the signed-in parent's family log, as it is on this phone, wherever they pick. Lives as
 * long as the app, so turning the phone does not stop it.
 */
class CopyFlow(
    private val entries: EntryTable,
    private val memories: MemoryTable,
    context: Flow<LogContext?>,
    private val scope: CoroutineScope,
    private val today: () -> LocalDate = LocalDate::now,
) {
    private val steps = MutableStateFlow<CopyState>(CopyState.Ready())
    val state: StateFlow<CopyState> = steps.asStateFlow()

    private val current: StateFlow<LogContext?> = context.stateIn(scope, SharingStarted.Eagerly, null)

    // Goes up when the parent signs out, so a copy begun before that shows nothing afterwards.
    @Volatile private var turn = 0

    /**
     * Copies [baby]'s log into [place]. When that fails, a file that was new is deleted, so it cannot pass
     * for a copy; one that was there before is left, and the parent is told if it may be damaged.
     */
    fun save(
        baby: CopiedBaby,
        place: CopyPlace,
    ) {
        val mine = ++turn
        steps.value = CopyState.Saving
        scope.launch {
            val copy = attempt { copyOf(baby) }
            // Made whole before the picked file is touched: an older copy there is emptied only for a good one.
            val bytes = copy?.let { attempt { ByteArrayOutputStream().also(it::writeTo).toByteArray() } }
            val new = attempt { place.isNew() } == true
            val written = bytes?.let { attempt { place.write(it) } } != null
            if (!written && new) attempt { place.delete() }
            val next =
                when {
                    copy != null && written -> CopyState.Done(copy.size, today())
                    bytes == null || new -> CopyState.Ready(NOT_COPIED)
                    else -> CopyState.Ready(NOT_REPLACED)
                }
            if (mine == turn) steps.value = next
        }
    }

    /** What [step] gives, or null when it fails. */
    private suspend fun <T> attempt(step: suspend () -> T): T? =
        try {
            step()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
        ) {
            null
        }

    /** Null without a family, or when it changed while its records were read: they may be half gone. */
    private suspend fun copyOf(baby: CopiedBaby): FamilyCopy? {
        val family = current.value ?: return null
        val logged = entries.rows(family.familyId, family.childId).first()
        val remembered = memories.rows(family.familyId, family.childId).first()
        return FamilyCopy(family, baby, logged, remembered, today()).takeIf { family.sameAs(current.value) }
    }

    /** Back to the start when the screen closes, unless a copy is being saved: its result shows next time. */
    fun leave() = steps.update { if (it == CopyState.Saving) it else CopyState.Ready() }

    /** Back to the start whatever is going on: when the parent signs out. */
    fun forget() {
        turn++
        steps.value = CopyState.Ready()
    }
}
