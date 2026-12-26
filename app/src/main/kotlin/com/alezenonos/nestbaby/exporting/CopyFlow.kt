package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.logbook.EntryTable
import com.alezenonos.nestbaby.logbook.HealthTable
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryTable
import com.alezenonos.nestbaby.logbook.sameAs
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.PhotoStore
import com.alezenonos.nestbaby.reports.HandledFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.OutputStream
import java.time.LocalDate

const val NOT_COPIED = "The copy couldn't be saved there. You can try again, or pick another place."
const val NOT_REPLACED =
    "The copy couldn't be saved there, and the file in that place may be damaged. Save a new copy somewhere else."

/** The file the parent picked on the phone's save screen, which makes it, empty, before the app has it. */
interface CopyPlace {
    val at: SavedAt

    /** Whether it holds nothing yet; false also when the phone cannot tell. */
    suspend fun isNew(): Boolean

    /** Replaces whatever is in it with what [content] writes. */
    suspend fun write(content: suspend (OutputStream) -> Unit)

    suspend fun delete()
}

/** Where the parent is in saving a copy. */
sealed interface CopyState {
    /** Nothing saved yet, or the last try failed, which [message] says. */
    data class Ready(
        val message: String? = null,
    ) : CopyState

    /** Busy; getting photo number [photo] while there are any to get. */
    data class Saving(
        val photo: Int = 0,
        val of: Int = 0,
    ) : CopyState

    /**
     * Saved with [photos] photos; [missing] more could not be fetched. [remind] is whether photos are still in no
     * copy away from this phone, for which the reminder comes back. [olderNeeded] is whether a memory names a photo
     * that is not in the app, such as one of a saved copy whose photos were not brought back: an older copy may
     * be the only place that has it.
     */
    data class Done(
        val records: Int,
        val on: LocalDate,
        val photos: Int = 0,
        val missing: Int = 0,
        val at: SavedAt = SavedAt.ELSEWHERE,
        val remind: Boolean = false,
        val olderNeeded: Boolean = false,
    ) : CopyState
}

/** The phone's tables a copy is made of. */
class LogTables(
    internal val entries: EntryTable,
    internal val memories: MemoryTable,
    internal val health: HealthTable,
)

/**
 * Saves a copy of the signed-in parent's family log, as it is on this phone, wherever they pick, with the full
 * [photos] that can be fetched, and has the [record] remember which. Lives as long as the app, so turning the
 * phone does not stop it.
 */
class CopyFlow(
    private val tables: LogTables,
    private val photos: PhotoStore?,
    context: Flow<LogContext?>,
    private val scope: CoroutineScope,
    val record: CopyRecord,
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
        steps.value = CopyState.Saving()
        val family = current.value
        scope.launch {
            // All fetched before the picked file is touched: an older copy there is emptied only for a good one.
            val copy = family?.let { attempt { copyOf(it, baby) } }
            val fetched = copy?.let { fetched(it.photoIds, mine) }.orEmpty()
            val ready = copy?.takeIf { mine == turn && family.sameAs(current.value) }
            val new = attempt { place.isNew() } == true
            val written =
                ready != null && attempt { place.write { ready.writeTo(it, fetched, pictures(family, mine)) } } != null
            if (!written && new) attempt { place.delete() }
            if (mine != turn) return@launch
            val next =
                when {
                    ready != null && written -> done(ready, fetched, place.at)
                    ready == null || new -> CopyState.Ready(NOT_COPIED)
                    else -> {
                        // It may have been the copy that the photos were in.
                        if (place.at != SavedAt.THIS_PHONE) record.clear()
                        CopyState.Ready(NOT_REPLACED)
                    }
                }
            steps.value = next
        }
    }

    /** A copy on this phone is lost with it, so it counts for no photo and only puts the reminder off. */
    private suspend fun done(
        copy: FamilyCopy,
        fetched: List<String>,
        at: SavedAt,
    ): CopyState.Done {
        val on = today()
        if (at == SavedAt.THIS_PHONE) record.later(on) else record.saved(fetched, on)
        val remind = at == SavedAt.THIS_PHONE && size.first().new > 0
        val missing = copy.photoIds.size - fetched.size
        return CopyState.Done(copy.size, on, fetched.size, missing, at, remind, copy.namesOthers)
    }

    /** What a copy made now would hold: the photos of the memories on show, as the log and the photos change. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val size: Flow<CopySize> =
        current.flatMapLatest { family ->
            if (family == null || photos == null) {
                flowOf(CopySize())
            } else {
                val rows = tables.memories.rows(family.familyId, family.childId)
                combine(photos.photos, rows, photos.fullSizes, record.state) { all, memories, sizes, copied ->
                    sizeOf(memories.flatMap { all[it.id].orEmpty() }, sizes, copied)
                }
            }
        }

    /** A photo still to be fetched is taken to be as large as the others. */
    private fun sizeOf(
        photos: List<Photo>,
        sizes: Map<String, Long>,
        copied: CopiedPhotos,
    ): CopySize {
        val offered = photos.filterNot { it.gone }
        val known = offered.mapNotNull { sizes[it.id] }
        val each = if (known.isEmpty()) 0 else known.sum() / known.size
        val bytes = known.sum() + each * (offered.size - known.size)
        return CopySize(offered.size, copied.missing(offered, sizes.keys), bytes)
    }

    /** Those of the photos [ids] that this phone now has in full; the encrypted files stay on it. */
    private suspend fun fetched(
        ids: List<String>,
        mine: Int,
    ): List<String> =
        ids.filterIndexed { index, id ->
            if (mine == turn) steps.value = CopyState.Saving(index + 1, ids.size)
            mine == turn && attempt { photos?.picture(id, PhotoSize.FULL) } != null
        }

    /** Gives the photos of [family], and fails once it has signed out: half a copy must not pass for one. */
    private fun pictures(
        family: LogContext,
        mine: Int,
    ): suspend (String) -> ByteArray =
        { id ->
            val picture = photos?.picture(id, PhotoSize.FULL)
            checkNotNull(picture.takeIf { mine == turn && family.sameAs(current.value) }) { "No longer here" }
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
            HandledFailures.tell(failed)
            null
        }

    private suspend fun copyOf(
        family: LogContext,
        baby: CopiedBaby,
    ): FamilyCopy {
        val rows =
            LogRows(
                tables.entries.rows(family.familyId, family.childId).first(),
                tables.memories.rows(family.familyId, family.childId).first(),
                tables.health.rows(family.familyId, family.childId).first(),
            )
        return FamilyCopy(family, baby, rows, today(), photos?.all().orEmpty())
    }

    /** Back to the start when the screen closes, unless a copy is being saved: its result shows next time. */
    fun leave() = steps.update { if (it is CopyState.Saving) it else CopyState.Ready() }

    /** Back to the start whatever is going on: when the parent signs out. */
    fun forget() {
        turn++
        steps.value = CopyState.Ready()
    }
}
