package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.MemoryTable
import com.alezenonos.nestbaby.logbook.sameAs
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray

const val FOLDER_UNREADABLE = "The folder couldn't be opened. Nothing was added."

/** A file in the folder the parent chose, at an [address] that [PhotoFolder.ready] makes readable. */
data class SavedFile(
    val name: String,
    val address: String,
)

/**
 * A picture for a memory. [name] is the file name it had in another app; null when it was just picked. [id] is the
 * family's photo it is a copy of; null for a new one.
 */
data class SavedPhoto(
    val memoryId: String,
    val name: String?,
    val address: String,
    val id: String? = null,
)

/** A folder set against the photos the memories name or lost; [missing] holds the titles of memories without theirs. */
data class SavedMatch(
    val toAdd: List<SavedPhoto>,
    val missing: List<String>,
    val alreadyHere: Int,
    val noRoom: Int,
)

/** Where the parent is in adding a folder of saved photos. */
sealed interface SavedPhotosStep {
    data object Idle : SavedPhotosStep

    data object Looking : SavedPhotosStep

    data class Found(
        val match: SavedMatch,
    ) : SavedPhotosStep

    /** Busy with photo number [now]. */
    data class Adding(
        val now: Int,
        val of: Int,
    ) : SavedPhotosStep

    data class Done(
        val added: Int,
        val failed: Int,
        val noRoom: Int = 0,
    ) : SavedPhotosStep
}

/** The step the screen shows, with a [message] when something went wrong. */
data class SavedPhotosState(
    val step: SavedPhotosStep = SavedPhotosStep.Idle,
    val message: String? = null,
)

/** The folder the parent chose, or a file that holds one. */
interface PhotoFolder {
    /** What the parent is told when it cannot be read. */
    val unreadable: String get() = FOLDER_UNREADABLE

    /** The files in it; throws when it cannot be read. */
    suspend fun files(): List<SavedFile>

    /** Where the app can read the file at [address] until the next one is asked for; throws when it cannot. */
    suspend fun ready(address: String): String = address

    /** Gives up the app's access to it. */
    fun close()
}

/**
 * Attaches a folder of photos saved from another app to the memories brought in from it, by file name, and brings
 * back photos this phone no longer has from a saved copy. Lives as long as the app, so leaving the
 * screen does not stop photos already agreed to.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SavedPhotosFlow(
    memories: MemoryTable,
    private val store: PhotoStore,
    context: Flow<LogContext?>,
    private val scope: CoroutineScope,
) {
    private val steps = MutableStateFlow(SavedPhotosState())
    val state: StateFlow<SavedPhotosState> = steps.asStateFlow()

    private class Memories(
        val family: LogContext,
        val rows: List<MemoryRow>,
    )

    private val current: StateFlow<LogContext?> = context.stateIn(scope, SharingStarted.Eagerly, null)

    // Null until the family and its memories are known.
    private val known: StateFlow<Memories?> =
        current
            .flatMapLatest { family ->
                if (family == null) {
                    flowOf(null)
                } else {
                    memories.rows(family.familyId, family.childId).map { rows -> Memories(family, rows) }
                }
            }.stateIn(scope, SharingStarted.Eagerly, null)

    /** The memory's title for each photo it names that is not here yet and still fits, or that this phone lost. */
    val missing: StateFlow<List<String>> =
        combine(known, store.photos) { known, photos -> match(known?.rows.orEmpty(), photos, emptyList()).missing }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    // The work the screen shows: a new object each time, so older work stops. Changed only under the lock,
    // together with the step.
    private class Work(
        val folder: PhotoFolder,
    ) {
        var family: LogContext? = null
    }

    private var work: Work? = null

    init {
        scope.launch {
            var known = false
            current.collect { family ->
                // What a folder has for one family is never shown to the next, or kept by a parent who left it.
                if (family != null) {
                    forgetUnless(family)
                } else if (known) {
                    forget()
                }
                known = family != null
            }
        }
    }

    /** Shows what [folder] has for the memories. */
    fun choose(folder: PhotoFolder) {
        val mine = Work(folder)
        start(mine, SavedPhotosState(SavedPhotosStep.Looking))
        scope.launch {
            try {
                val files = folder.files()
                val memories = known.filterNotNull().first()
                val match = match(memories.rows, store.photos.value, files)
                show(mine, SavedPhotosState(SavedPhotosStep.Found(match)), memories.family)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (
                @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
            ) {
                HandledFailures.tell(failed)
                end(mine, SavedPhotosState(message = folder.unreadable))
            }
        }
    }

    /** Adds the photos that were found. */
    fun add() {
        val (mine, found) = begin() ?: return
        scope.launch {
            var done = SavedPhotosStep.Done(added = 0, failed = 0)
            for ((index, photo) in found.match.toAdd.withIndex()) {
                val adding = SavedPhotosStep.Adding(index + 1, found.match.toAdd.size)
                if (!show(mine, SavedPhotosState(adding), mine.family)) return@launch
                when (addOne(photo, mine.folder)) {
                    Added.YES -> done = done.copy(added = done.added + 1)
                    Added.FAILED -> done = done.copy(failed = done.failed + 1)
                    Added.NO_ROOM -> done = done.copy(noRoom = done.noRoom + 1)
                    Added.NOT_NEEDED -> Unit
                    Added.NO_KEY -> {
                        show(mine, SavedPhotosState(found, NO_KEY_YET), mine.family)
                        return@launch
                    }
                }
            }
            end(mine, SavedPhotosState(done))
        }
    }

    private enum class Added { YES, FAILED, NO_ROOM, NOT_NEEDED, NO_KEY }

    // Looked at again for each: the other parent's changes may have arrived since the folder was matched.
    private suspend fun addOne(
        photo: SavedPhoto,
        folder: PhotoFolder,
    ): Added {
        val here = store.photos.value[photo.memoryId].orEmpty()
        val remembered =
            known.value
                ?.rows
                .orEmpty()
                .any { it.id == photo.memoryId }
        val lost = here.any { it.gone && it.id == photo.id }
        val needed = if (photo.id == null) !here.named(photo.name) else lost
        return when {
            !remembered || !needed -> Added.NOT_NEEDED
            !lost && here.size >= PHOTO_LIMIT -> Added.NO_ROOM
            else ->
                when (addReady(photo, folder)) {
                    null -> Added.YES
                    MEMORY_GONE -> Added.NOT_NEEDED
                    NO_KEY_YET -> Added.NO_KEY
                    else -> Added.FAILED
                }
        }
    }

    private suspend fun addReady(
        photo: SavedPhoto,
        folder: PhotoFolder,
    ): String? {
        val address =
            try {
                folder.ready(photo.address)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (
                @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
            ) {
                HandledFailures.tell(failed)
                return NOT_ADDED
            }
        return store.addSaved(photo.copy(address = address))
    }

    /** Back to the start when the screen closes, unless photos are being added: that goes on. */
    @Synchronized
    fun leave() {
        if (steps.value.step !is SavedPhotosStep.Adding) forget()
    }

    /** Back to the start: when the parent leaves the screen, or signs out. */
    fun forget() = start(null, SavedPhotosState())

    @Synchronized
    private fun forgetUnless(family: LogContext) {
        if (work?.family?.sameAs(family) == false) forget()
    }

    @Synchronized
    private fun start(
        next: Work?,
        state: SavedPhotosState,
    ) {
        work?.folder?.close()
        work = next
        steps.value = state
    }

    /** Takes what was found, once: a second tap finds it already being added. */
    @Synchronized
    private fun begin(): Pair<Work, SavedPhotosStep.Found>? {
        val found = steps.value.step as? SavedPhotosStep.Found
        val mine = work
        if (found == null || mine == null) return null
        steps.value = SavedPhotosState(SavedPhotosStep.Adding(1, found.match.toAdd.size))
        return mine to found
    }

    /** Shows [state] of [mine]; false when the parent has left it or the family is no longer [family]. */
    @Synchronized
    private fun show(
        mine: Work,
        state: SavedPhotosState,
        family: LogContext?,
    ): Boolean {
        val current = mine === work && family != null && family.sameAs(current.value)
        if (current) {
            mine.family = family
            steps.value = state
        }
        return current
    }

    @Synchronized
    private fun end(
        mine: Work,
        state: SavedPhotosState,
    ) {
        if (mine === work) start(null, state)
    }
}

/** "12 photos". */
fun photosText(count: Int): String = if (count == 1) "1 photo" else "$count photos"

fun addedText(done: SavedPhotosStep.Done): String {
    val count = if (done.added == 0) "No photos" else photosText(done.added)
    return "$count added"
}

private fun match(
    memories: List<MemoryRow>,
    photos: Map<String, List<Photo>>,
    files: List<SavedFile>,
): SavedMatch {
    val named = memories.flatMap { it.names() }.map { it.lowercase() }.toSet()
    // A file with the exact name wins over a copy of it, and one that a memory names is no copy.
    val copies = files.filter { it.name.lowercase() !in named }.associateBy { it.name.withoutCopyNumber() }
    val byName = copies.mapKeys { it.key.lowercase() } + files.associateBy { it.name.lowercase() }
    val byId = copies.mapKeys { it.key.photoId() } + files.associateBy { it.name.photoId() }
    val toAdd = mutableListOf<SavedPhoto>()
    val missing = mutableListOf<String>()
    var alreadyHere = 0
    var noRoom = 0
    for (memory in memories) {
        val saved = photos[memory.id].orEmpty()
        val gone = saved.filter { it.gone }
        for (photo in gone) {
            val file = byId[photo.id] ?: byName[photo.sourceName?.lowercase()]
            if (file == null) {
                missing += memory.title
            } else {
                toAdd += SavedPhoto(memory.id, file.name, file.address, photo.id)
            }
        }
        val (here, wanted) = memory.names().partition { saved.named(it) }
        alreadyHere += here.count { !gone.named(it) }
        val room = (PHOTO_LIMIT - saved.size).coerceAtLeast(0)
        // The photos in the folder first: one that is missing does not take their place.
        val (inFolder, absent) = wanted.partition { it.lowercase() in byName }
        val fitting = (inFolder + absent).take(room)
        noRoom += wanted.size - fitting.size
        for (name in fitting) {
            val file = byName[name.lowercase()]
            if (file == null) missing += memory.title else toAdd += SavedPhoto(memory.id, name, file.address)
        }
    }
    return SavedMatch(toAdd, missing, alreadyHere, noRoom)
}

// "Save a copy" ends a photo's file name with its id.
private const val ID_LENGTH = 36

private fun String.photoId() = removeSuffix(".jpg").takeLast(ID_LENGTH)

// What phones add when a folder already has a file with that name: "a 1.jpg", "a (1).jpg" or "a(1).jpg".
private val COPY_NUMBER = Regex("""( \d{1,2}| ?\(\d{1,2}\))(?=\.[^.]+$)""")

private fun String.withoutCopyNumber() = replace(COPY_NUMBER, "")

private fun List<Photo>.named(name: String?) = any { it.sourceName == name }

private fun MemoryRow.names(): List<String> {
    val names = photoNames?.let { runCatching { Json.parseToJsonElement(it).jsonArray }.getOrNull() }.orEmpty()
    return names
        .filterIsInstance<JsonPrimitive>()
        .filter { it.isString }
        .map { it.content }
        .distinct()
}
