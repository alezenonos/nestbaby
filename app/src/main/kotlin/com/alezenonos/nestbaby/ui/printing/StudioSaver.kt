package com.alezenonos.nestbaby.ui.printing

import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.printing.PrintKind
import com.alezenonos.nestbaby.reports.HandledFailures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where the app is in making files for a print studio. */
internal sealed interface StudioState {
    /** Nothing asked for yet, or the last try ended with a [problem]. */
    data class Ready(
        val problem: StudioProblem? = null,
    ) : StudioState

    data object GettingPhotos : StudioState

    /** Waits for the parent to say whether to go on [without] so many photos, and with so many [small] copies. */
    data class Asking(
        val without: Int,
        val small: Int,
    ) : StudioState

    /** Making page number [page]. */
    data class Making(
        val page: Int,
        val of: Int,
    ) : StudioState

    data class Done(
        val pages: Int,
    ) : StudioState
}

/** What went wrong: nothing was saved, or the file that was in its place before may be damaged. */
internal enum class StudioProblem { NOT_SAVED, OLD_FILE_DAMAGED }

/** Files to make for a studio, in a place the parent picked. */
internal interface StudioOrder {
    /** What the files are of. */
    val kind: PrintKind

    /** Whether the photos print so small that the small copy the phone keeps is sharp enough. */
    val smallWillDo: Boolean

    /** Gets the memories and their photos. */
    suspend fun prepare(): ReadyToPrint

    /** Writes the pages of [memories], telling [onPage] the number of each, from 1, and how many there are. */
    suspend fun make(
        memories: List<PrintedMemory>,
        onPage: (Int, Int) -> Unit,
    ): Int

    /**
     * Removes what was made, so that half an album does not pass for a whole one; false when it wrote over an older
     * file, which it leaves.
     */
    suspend fun discard(): Boolean

    /** Gives up the access to the place. */
    fun close()
}

/** Makes files for a print studio. Lives as long as the app, so turning the phone does not stop it. */
internal class StudioSaver(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val steps = MutableStateFlow<StudioState>(StudioState.Ready())
    val state: StateFlow<StudioState> = steps.asStateFlow()

    private var job: Job? = null
    private var answered = CompletableDeferred<Boolean>()
    private var choosing = false
    private var kind: PrintKind? = null

    /** What the screen has something to show about that the parent has not left behind, or null for nothing. */
    val unseen: PrintKind? get() = kind.takeIf { steps.value != StudioState.Ready() }

    // A cancelled one is busy until it has cleaned up.
    private val busy get() = job?.isCompleted == false

    /** The parent goes to pick a place. */
    fun choose() {
        choosing = true
    }

    /**
     * Makes the files of [order], for the place just picked. When the phone closed the app behind the picker, the
     * memories and photos may not be back yet, so the parent has to ask again.
     */
    fun save(order: StudioOrder) {
        if (busy) return
        kind = order.kind
        val known = choosing
        choosing = false
        steps.value = StudioState.GettingPhotos
        job =
            // Starts at once, so that a cancel that comes early still ends properly.
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                var end: StudioState = StudioState.Ready()
                try {
                    end = if (known) made(order) else StudioState.Ready(StudioProblem.NOT_SAVED)
                } finally {
                    withContext(NonCancellable) {
                        val damaged = end !is StudioState.Done && attempt { order.discard() } == false
                        order.close()
                        steps.value = if (damaged) StudioState.Ready(StudioProblem.OLD_FILE_DAMAGED) else end
                    }
                }
            }
    }

    private suspend fun made(order: StudioOrder): StudioState {
        val pages =
            attempt {
                val ready = order.prepare()
                if (goOn(ready, order.smallWillDo)) {
                    order.make(ready.memories) { page, of -> steps.value = StudioState.Making(page, of) }
                } else {
                    0
                }
            }
        return when (pages) {
            null -> StudioState.Ready(StudioProblem.NOT_SAVED)
            0 -> StudioState.Ready()
            else -> StudioState.Done(pages)
        }
    }

    private suspend fun goOn(
        ready: ReadyToPrint,
        smallWillDo: Boolean,
    ): Boolean {
        val photos = if (smallWillDo) emptyList() else ready.memories.flatMap { it.photos }
        val small = photos.count { it.size == PhotoSize.SMALL }
        if (ready.without == 0 && small == 0) return true
        answered = CompletableDeferred()
        steps.value = StudioState.Asking(ready.without, small)
        return answered.await().also { steps.value = StudioState.GettingPhotos }
    }

    /** The parent's answer: make the pages without the missing photos, or not at all. */
    fun answer(goOn: Boolean) {
        answered.complete(goOn)
    }

    /** Stops, and removes what was made so far. */
    fun cancel() {
        job?.cancel()
    }

    /**
     * When the screen closes: pages being made go on, and the result shows next time. Before that it stops, for
     * nobody would see its question about missing photos.
     */
    fun leave() {
        if (busy) interrupt() else steps.value = StudioState.Ready()
    }

    /** As [leave], when something else took the screen's place: a result the parent may not have seen yet stays. */
    fun interrupt() {
        if (busy && steps.value !is StudioState.Making) cancel()
    }

    /** When the parent signs out. */
    fun forget() {
        cancel()
        leave()
    }

    /** What [step] gives, or null when it fails: the place is full or gone, or the phone is short of memory. */
    private suspend fun <T> attempt(step: suspend () -> T): T? =
        try {
            step()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OutOfMemoryError) {
            null
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
        ) {
            HandledFailures.tell(failed)
            null
        }
}
