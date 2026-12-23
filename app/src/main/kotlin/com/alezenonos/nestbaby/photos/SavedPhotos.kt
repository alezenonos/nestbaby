package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.MemoryTable
import com.alezenonos.nestbaby.logbook.sameAs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray

const val FOLDER_UNREADABLE = "The folder couldn't be opened. Nothing was added."

/** A file in the folder the parent chose, at an [address] the app can read. */
data class SavedFile(
    val name: String,
    val address: String,
)

/** A picture for a memory. [name] is the file name it had in another app; null when it was just picked. */
data class SavedPhoto(
    val memoryId: String,
    val name: String?,
    val address: String,
)

/** A folder set against the photos the memories name; [missing] holds the titles of memories without theirs. */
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
    ) : SavedPhotosStep
}

/** The step the screen shows, with a [message] when something went wrong. */
data class SavedPhotosState(
    val step: SavedPhotosStep = SavedPhotosStep.Idle,
    val message: String? = null,
)

/**
 * Attaches a folder of photos saved from another app to the memories brought in from it, by file name. Lives as
 * long as the app, so leaving the screen does not stop photos already agreed to.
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

    private val current: StateFlow<LogContext?> = context.stateIn(scope, SharingStarted.Eagerly, null)
    private val rows: StateFlow<List<MemoryRow>> =
        current
            .flatMapLatest { it?.let { of -> memories.rows(of.familyId, of.childId) } ?: flowOf(emptyList()) }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** How many photos the memories name that are not here yet and still fit. */
    val waiting: StateFlow<Int> =
        combine(rows, store.photos) { rows, photos -> match(rows, photos, emptyList()).missing.size }
            .stateIn(scope, SharingStarted.Eagerly, 0)

    // Goes up when the parent leaves or signs out, so work begun before that stops.
    @Volatile private var turn = 0

    /** Shows what the folder that [list] reads has for the memories. */
    fun choose(list: suspend () -> List<SavedFile>) {
        val mine = ++turn
        steps.value = SavedPhotosState(SavedPhotosStep.Looking)
        scope.launch {
            val next =
                try {
                    SavedPhotosState(SavedPhotosStep.Found(match(rows.value, store.photos.value, list())))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (
                    @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
                ) {
                    SavedPhotosState(message = FOLDER_UNREADABLE)
                }
            if (mine == turn) steps.value = next
        }
    }

    /** Adds the photos that were found, one at a time: each is a large picture. */
    fun add() {
        val found = state.value.step as? SavedPhotosStep.Found ?: return
        val family = current.value ?: return
        val mine = turn
        scope.launch {
            var added = 0
            var failed = 0
            for ((index, photo) in found.match.toAdd.withIndex()) {
                if (mine != turn) return@launch
                if (!family.sameAs(current.value)) return@launch forget()
                steps.value = SavedPhotosState(SavedPhotosStep.Adding(index + 1, found.match.toAdd.size))
                if (store.photos.value.has(photo.memoryId, photo.name)) continue
                when (store.addSaved(photo)) {
                    null -> added++
                    NO_KEY_YET -> {
                        if (mine == turn) steps.value = SavedPhotosState(found, NO_KEY_YET)
                        return@launch
                    }
                    else -> failed++
                }
            }
            if (mine == turn) steps.value = SavedPhotosState(SavedPhotosStep.Done(added, failed))
        }
    }

    /** Back to the start: when the parent leaves the screen, or signs out. */
    fun forget() {
        turn++
        steps.value = SavedPhotosState()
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
    val byName = files.associateBy { it.name.lowercase() }
    val toAdd = mutableListOf<SavedPhoto>()
    val missing = mutableListOf<String>()
    var alreadyHere = 0
    var noRoom = 0
    for (memory in memories) {
        val (here, wanted) = memory.names().partition { photos.has(memory.id, it) }
        alreadyHere += here.size
        val fitting = wanted.take((PHOTO_LIMIT - photos[memory.id].orEmpty().size).coerceAtLeast(0))
        noRoom += wanted.size - fitting.size
        for (name in fitting) {
            val file = byName[name.lowercase()]
            if (file == null) missing += memory.title else toAdd += SavedPhoto(memory.id, name, file.address)
        }
    }
    return SavedMatch(toAdd, missing, alreadyHere, noRoom)
}

private fun Map<String, List<Photo>>.has(
    memoryId: String,
    name: String?,
) = this[memoryId].orEmpty().any { it.sourceName == name }

private fun MemoryRow.names(): List<String> {
    val names = photoNames?.let { runCatching { Json.parseToJsonElement(it).jsonArray }.getOrNull() }.orEmpty()
    return names
        .filterIsInstance<JsonPrimitive>()
        .filter { it.isString }
        .map { it.content }
        .distinct()
}
