package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.reports.HandledFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/** What the parent reads when a photo needs the family's key and this phone never had it. */
const val NO_KEY_YET = "Connect to the internet once to add your first photo, then try again."

/** What the parent reads when a picked picture could not be read. */
const val NOT_ADDED = "A photo couldn't be added. Try picking it again."

/** A photo's memory was never saved, or is deleted. Not said to a parent who just wrote the memory. */
const val MEMORY_GONE = "The photo's memory is no longer here."

/**
 * The family's photos on this phone: adds and removes them at once, with or without signal, and brings the
 * files in step with the store in the background. A file is uploaded once the server has the photo's record.
 * [context] is the signed-in parent's family; null while there is none, or for a guest. [worker] is where a
 * picture is read and decrypted, never on the screen's thread.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyPhotos(
    private val parts: PhotoParts,
    context: Flow<LogContext?>,
    private val scope: CoroutineScope,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
    private val now: () -> Instant = Instant::now,
) : PhotoStore {
    private val table = parts.table
    private val files = parts.files
    private val keys = PhotoKeys(files, parts.safe)
    private val transfer = PhotoTransfer(parts, keys)

    private class Known(
        val family: LogContext,
        val rows: List<PhotoRow>,
    )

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
        combine(known, files.changes) { known, _ -> files.shown(known?.rows.orEmpty()) }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    private val said = Channel<String>(Channel.BUFFERED)

    /** Messages for the parent about photos that could not be added, each once. */
    val problems: Flow<String> = said.receiveAsFlow()

    // Held while a photo's files and record are saved together, so the clean-up never sees one without the other.
    private val saving = Mutex()

    private val adding = AtomicInteger()

    init {
        scope.launch { keepInStep() }
    }

    /**
     * How many photos would be lost if this phone were cleared now, besides those whose record still waits to
     * upload: the phone counts those among its other changes. Pictures still being made ready count too.
     */
    suspend fun waitingCount(): Int = adding.get() + (files.waiting().intersect(table.ids()) - table.unsentIds()).size

    override fun add(
        memoryId: String,
        picked: List<String>,
    ) {
        val family = current.value ?: return
        adding.addAndGet(picked.size)
        scope.launch {
            val problems =
                picked.mapNotNull { address ->
                    val photo = SavedPhoto(memoryId, null, address)
                    attempt(NOT_ADDED) { addOne(family, photo) }.also { adding.decrementAndGet() }
                }
            problems.firstOrNull { it != MEMORY_GONE }?.let(said::trySend)
        }
    }

    override suspend fun addSaved(photo: SavedPhoto): String? {
        val family = current.value ?: return NOT_ADDED
        adding.incrementAndGet()
        try {
            return attempt(NOT_ADDED) { addOne(family, photo) }
        } finally {
            adding.decrementAndGet()
        }
    }

    override fun remove(ids: Set<String>) {
        scope.launch { ids.forEach { attempt(Unit) { table.delete(it) } } }
    }

    override suspend fun preview(picked: String): ByteArray? = attempt(null) { parts.pictures.preview(picked) }

    override suspend fun picture(
        id: String,
        size: PhotoSize,
    ): ByteArray? {
        val row = known.value?.rows?.firstOrNull { it.id == id } ?: return null
        return withContext(worker) {
            // Fetched when it is not here, or is here but damaged.
            transfer.here(row, size) ?: attempt(null) {
                transfer.fetch(row, size)
                transfer.here(row, size)
            }
        }
    }

    /** Adds one picture; what to tell the parent when that cannot be done, else null. */
    private suspend fun addOne(
        family: LogContext,
        photo: SavedPhoto,
    ): String? {
        val began = files.turn
        val familyKey = keys.inUse(family.familyId) ?: askedKey(family)
        val picture = familyKey?.let { parts.pictures.read(photo.address) }
        return when {
            familyKey == null -> NO_KEY_YET
            picture == null -> NOT_ADDED
            !table.awaitMemory(photo.memoryId) -> MEMORY_GONE
            save(Adding(family, photo, familyKey, began), picture) -> null
            // Signed out meanwhile: nobody to tell.
            else -> NOT_ADDED.takeIf { began == files.turn }
        }
    }

    private suspend fun askedKey(family: LogContext): FamilyKey? {
        attempt(Unit) { transfer.askKeys(family) }
        return keys.inUse(family.familyId)
    }

    private class Adding(
        val family: LogContext,
        val photo: SavedPhoto,
        val familyKey: FamilyKey,
        val began: Int,
    )

    private suspend fun save(
        adding: Adding,
        picture: Picture,
    ): Boolean =
        saving.withLock {
            val id = UUID.randomUUID().toString()
            val key = PhotoLock.newKey()
            val family = adding.family
            val copies = listOf(PhotoSize.SMALL to picture.small, PhotoSize.FULL to picture.full)
            val whole =
                copies.all { (size, bytes) ->
                    files.save(id, size, PhotoLock.lock(bytes, key, size.nameFor(id)), adding.began)
                } &&
                    files.setWaiting(id, true)
            if (whole) {
                val locked = PhotoLock.lockKey(key, adding.familyKey.secret, id)
                table.insert(
                    PhotoRow(
                        id = id,
                        familyId = family.familyId,
                        memoryId = adding.photo.memoryId,
                        keyId = adding.familyKey.id,
                        lockedKey = locked,
                        authorId = family.authorId,
                        createdAt = now().toString(),
                        sourceName = adding.photo.name,
                    ),
                )
            }
            whole
        }

    // Runs again whenever the records change; while something is left to do, also after a wait that doubles.
    private suspend fun keepInStep() {
        val changed = Channel<Unit>(Channel.CONFLATED)
        scope.launch { known.collect { changed.trySend(Unit) } }
        var wait = FIRST_WAIT
        while (true) {
            val news =
                if (inStep()) {
                    changed.receive()
                } else {
                    withTimeoutOrNull(wait) { changed.receive() }
                }
            wait = if (news == null) (wait * 2).coerceAtMost(LONGEST_WAIT) else FIRST_WAIT
        }
    }

    /** One round of cleaning up, uploading and downloading; false when something is left for later. */
    private suspend fun inStep(): Boolean {
        val known = known.value ?: return true
        return attempt(false) {
            saving.withLock { files.keepOnly(table.ids()) }
            transfer.refreshKeys(known.family, known.rows)
            val sent = transfer.sendWaiting(known.rows)
            val fetched = known.rows.filterNot { it.id in files.here() }.map { transfer.fetch(it, PhotoSize.SMALL) }
            sent && fetched.all { it }
        }
    }

    private companion object {
        const val FIRST_WAIT = 3_000L
        const val LONGEST_WAIT = 600_000L
    }
}

/** The photos of [rows] by memory, in the order they were added. */
private fun PhotoFiles.shown(rows: List<PhotoRow>): Map<String, List<Photo>> {
    val here = here()
    val waiting = waiting()
    return rows
        .sortedWith(compareBy({ it.createdAt }, { it.id }))
        .map { Photo(it.id, it.memoryId, it.id in here, it.id in waiting, it.sourceName) }
        .groupBy { it.memoryId }
}

/** What [step] gives, or [otherwise] when it fails: no signal, or the phone's own database refused it. */
private suspend fun <T> attempt(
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
