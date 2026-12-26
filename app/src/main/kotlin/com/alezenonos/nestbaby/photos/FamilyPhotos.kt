package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.reports.HandledFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

/** What the parent reads when a photo needs the family's key and this phone never had it. */
const val NO_KEY_YET = "Connect to the internet once to add your first photo, then try again."

/** What the parent reads when a picked picture could not be read. */
const val NOT_ADDED = "A photo couldn't be added. Try picking it again."

/** A photo's memory was never saved, or is deleted. Not said to a parent who just wrote the memory. */
const val MEMORY_GONE = "The photo's memory is no longer here."

/**
 * The family's photos on this phone: adds and removes them at once, with or without signal, and brings the
 * files in step with the store in the background. The store only passes them on: a file is uploaded once the server
 * has the photo's record and there is another parent to get it, and is gone once both phones said they have it.
 * [context] is the signed-in parent's family; null while there is none, or for a guest. [worker] is where a
 * picture is read and decrypted, never on the screen's thread.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyPhotos(
    private val parts: PhotoParts,
    context: Flow<LogContext?>,
    private val scope: CoroutineScope,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
    now: () -> Instant = Instant::now,
) : PhotoStore {
    private val table = parts.table
    private val files = parts.files
    private val keys = PhotoKeys(files, parts.safe)
    private val transfer = PhotoTransfer(parts, keys)
    private val saver = PhotoSaver(parts, keys, transfer, now)

    private val current: StateFlow<LogContext?> = context.stateIn(scope, SharingStarted.Eagerly, null)
    private val known: StateFlow<Known?> =
        current
            .flatMapLatest { family ->
                if (family == null) {
                    flowOf(null)
                } else {
                    combine(table.rows(family.familyId), flowOf(family)) { rows, of -> Known(of, rows) }
                }
            }.stateIn(scope, SharingStarted.Eagerly, null)

    override val photos: StateFlow<Map<String, List<Photo>>> =
        combine(known, files.changes) { known, _ -> files.shown(known) }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    private val said = Channel<String>(Channel.BUFFERED)

    /** Messages for the parent about photos that could not be added, each once. */
    val problems: Flow<String> = said.receiveAsFlow()

    private val adding = AtomicInteger()

    override val canAdd: suspend () -> Boolean = { current.value?.let { saver.keyFor(it) } != null }

    // A photo may take the place of one being removed, which the server must hear of first.
    private var removing: Job? = null

    init {
        val changed = Channel<Unit>(Channel.CONFLATED)
        scope.launch { known.collect { changed.trySend(Unit) } }
        scope.launch { keepInStep(changed, ::inStep) }
    }

    /**
     * How many photos still have to upload for the other parent, besides those whose record waits too: the phone
     * counts those among its other changes. Pictures still being made ready count as well.
     */
    suspend fun waitingCount(): Int {
        val waiting = if (current.value?.hasOtherParent == true) files.waiting() else emptySet()
        return adding.get() + table.savedOf(waiting)
    }

    /** How many photos this phone would lose if it were cleared now, counted in the same way. */
    suspend fun leavingCount(): Int = adding.get() + table.savedOf(files.here(PhotoSize.FULL))

    override fun add(
        memoryId: String,
        picked: List<String>,
    ) = addAll(picked) { NewPhoto(it, memoryId = memoryId) }

    override fun addToNappy(
        entryId: String,
        picked: String,
    ) = addAll(listOf(picked)) { NewPhoto(it, entryId = entryId) }

    private fun addAll(
        picked: List<String>,
        photoAt: (String) -> NewPhoto,
    ) {
        val family = current.value ?: return
        adding.addAndGet(picked.size)
        val before = removing
        scope.launch {
            before?.join()
            val problems =
                picked.mapNotNull { address ->
                    val problem = attempt(NOT_ADDED) { saver.add(family, photoAt(address)) }
                    attempt(Unit) { parts.pictures.drop(address) }
                    adding.decrementAndGet()
                    problem
                }
            problems.firstOrNull { it != MEMORY_GONE }?.let(said::trySend)
        }
    }

    override suspend fun addSaved(photo: SavedPhoto): String? {
        val family = current.value ?: return NOT_ADDED
        adding.incrementAndGet()
        try {
            return attempt(NOT_ADDED) {
                if (photo.id == null) {
                    saver.add(family, NewPhoto(photo.address, photo.name, memoryId = photo.memoryId))
                } else {
                    val row = known.value?.rows?.firstOrNull { it.id == photo.id }
                    if (row == null) MEMORY_GONE else saver.bringBack(family, row, photo.address)
                }
            }
        } finally {
            adding.decrementAndGet()
        }
    }

    override fun remove(ids: Set<String>) {
        removing = scope.launch { ids.forEach { attempt(Unit) { table.delete(it) } } }
    }

    override fun drop(picked: String) {
        scope.launch { attempt(Unit) { parts.pictures.drop(picked) } }
    }

    override suspend fun preview(picked: String): ByteArray? = attempt(null) { parts.pictures.preview(picked) }

    override val all = suspend { files.shown(known.filterNotNull().first()) }

    override val fullSizes: Flow<Map<String, Long>> =
        files.changes
            .map { files.fullSizes }
            .distinctUntilChanged()
            .flowOn(worker)

    override suspend fun picture(
        id: String,
        size: PhotoSize,
    ): ByteArray? {
        val row = known.value?.rows?.firstOrNull { it.id == id } ?: return null
        return withContext(worker) {
            // Fetched when it is not here, or is here but damaged.
            transfer.here(row, size) ?: attempt(null) {
                if (row.deliveredAt == null) transfer.fetch(row, size)
                transfer.here(row, size)
            }
        }
    }

    /** One round of cleaning up, uploading and downloading; false when something is left for later. */
    private suspend fun inStep(): Boolean {
        val known = known.value ?: return true
        return attempt(false) {
            parts.owner.use(known.family.authorId)
            saver.tidy(known.family)
            transfer.refreshKeys(known.family, known.rows)
            // With one parent there is nobody to pass a photo on to.
            val sent = !known.family.hasOtherParent || transfer.sendWaiting(known.rows)
            // The small ones first: they are what the lists show.
            val fetched = PhotoSize.entries.map { size -> transfer.fetchMissing(known.family, known.rows, size) }
            val told = transfer.confirm(known.family, known.rows)
            sent && told && fetched.all { it }
        }
    }
}

private const val FIRST_WAIT = 3_000L
private const val LONGEST_WAIT = 600_000L

/** Takes a [step] whenever the records [changed]; while one leaves something to do, also after a wait that doubles. */
private suspend fun keepInStep(
    changed: Channel<Unit>,
    step: suspend () -> Boolean,
) {
    var wait = FIRST_WAIT
    while (true) {
        val news =
            if (step()) {
                changed.receive()
            } else {
                withTimeoutOrNull(wait) { changed.receive() }
            }
        wait = if (news == null) (wait * 2).coerceAtMost(LONGEST_WAIT) else FIRST_WAIT
    }
}

/** How many of the photos with these [ids] have a record that reached the server. */
private suspend fun PhotoTable.savedOf(ids: Set<String>) = (ids.intersect(ids()) - unsentIds()).size

private class Known(
    val family: LogContext,
    val rows: List<PhotoRow>,
)

/** The photos [known] by the memory or nappy they are on, in the order they were added. */
private fun PhotoFiles.shown(known: Known?): Map<String, List<Photo>> {
    val here = here()
    val shared = known?.family?.hasOtherParent == true
    val waiting = if (shared) waiting() else emptySet()
    return known
        ?.rows
        .orEmpty()
        .sortedWith(compareBy({ it.createdAt }, { it.id }))
        .map { row ->
            // An only parent's photos were never sent anywhere, so nothing is on its way.
            val gone = row.id !in here && (row.deliveredAt != null || !shared)
            val on = row.memoryId ?: row.entryId.orEmpty()
            val mine = known?.family?.isOtherParent(row.authorId) != true
            Photo(row.id, on, row.id in here, row.id in waiting, row.sourceName, gone, mine)
        }.groupBy { it.recordId }
}

/** What [step] gives, or [otherwise] when it fails: no signal, or the phone's own database refused it. */
internal suspend fun <T> attempt(
    otherwise: T,
    step: suspend () -> T,
): T =
    try {
        step()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (
        @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
    ) {
        HandledFailures.tell(failed)
        otherwise
    }
