package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.LogContext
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import com.alezenonos.nestbaby.logbook.Milk as LoggedMilk

const val NOT_AN_EXPORT = "That isn't an export file this app can read. Nothing was brought in."
const val A_PHOTO = "That's a photo, not an export file. The app asks for photos once your history is in."
const val SEVERAL_BABIES = "That file has records of more than one baby. Nothing was brought in."
const val UNREADABLE = "The file couldn't be opened. Nothing was brought in."
const val NOT_SAVED = "This phone couldn't save the records. Nothing was brought in; you can try again."
const val NOT_CHANGED = "This phone couldn't save that. You can try again."
const val FAMILY_CHANGED = "Your family on this phone changed. Nothing was brought in; choose the file again."

/** What the parent is told about a file before anything is saved. */
data class ImportSummary(
    val babyInFile: String?,
    /** New records by kind, for the kinds there are. */
    val counts: List<Pair<String, Int>>,
    val alreadyHere: Int,
    /** Records of undone imports that will show again: all that those imports hold. */
    val comingBack: Int,
    val leftOut: List<Pair<String, Int>>,
    val photos: Int,
    /** New bottles that do not say which milk they held. */
    val unsaidMilk: Int,
    /** The parent's answer for those. */
    val milk: LoggedMilk? = null,
    /** New records that look like ones already in the log. */
    val doubles: List<LikelyDouble> = emptyList(),
    /** The ids of those the parent wants added all the same. */
    val separate: Set<String> = emptySet(),
    /** Whether the file is a copy saved from this app, which holds the pictures too. */
    val savedCopy: Boolean = false,
    /** How many of [comingBack] this file does not have. */
    val notInFile: Int = 0,
) {
    /** The likely doubles that will not be brought in. */
    val leaving: Set<String> get() = doubles.map { it.id }.toSet() - separate

    /** How many new records will be brought in. */
    val fresh: Int get() = counts.sumOf { it.second } - leaving.size

    /** The bottles to be brought in that do not say which milk they held. */
    val milkToAsk: Int get() = unsaidMilk - doubles.count { !it.saysMilk && it.id in leaving }

    /** Whether there is something to save and every question is answered. */
    val canSave: Boolean get() = fresh + comingBack > 0 && (milkToAsk == 0 || milk != null)
}

/** Where the parent is in bringing in a file. */
sealed interface ImportStep {
    data object Choose : ImportStep

    data object Reading : ImportStep

    data class Summary(
        val summary: ImportSummary,
    ) : ImportStep

    data object Saving : ImportStep

    data class Done(
        val added: Int,
        val broughtBack: Int,
        /** Likely doubles that were not brought in. */
        val leftOut: Int = 0,
        val savedCopy: Boolean = false,
    ) : ImportStep
}

/** The step the screen shows, with a [message] when something went wrong. */
data class ImportState(
    val step: ImportStep = ImportStep.Choose,
    val message: String? = null,
)

/**
 * Brings a file from another app, or a saved copy, into the signed-in parent's family: reads it, sums it up, and saves
 * only what is new once the parent agrees. Lives as long as the app, so turning the phone loses nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ImportFlow(
    private val table: ImportTable,
    context: Flow<LogContext?>,
    internal val scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
    private val newImportId: () -> String = { UUID.randomUUID().toString() },
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val steps = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = steps.asStateFlow()

    /** The signed-in parent's family; null until this phone has one. */
    internal val current: StateFlow<LogContext?> = context.stateIn(scope, SharingStarted.Eagerly, null)

    /** The family's imports so far, newest first. */
    val imports: StateFlow<List<ImportBatch>> =
        current
            .flatMapLatest { it?.let { ctx -> table.batches(ctx.familyId) } ?: flowOf(emptyList()) }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private class Read(
        val file: ImportFile,
        val context: LogContext,
    )

    @Volatile private var read: Read? = null

    // Goes up when the parent leaves or signs out, so work begun before that shows nothing afterwards.
    @Volatile private var turn = 0

    /** Reads the file [open] gives and shows what is in it. */
    fun read(open: suspend () -> ImportFile) {
        val context = current.value ?: return show(ImportState(message = FAMILY_CHANGED))
        val mine = ++turn
        show(ImportState(ImportStep.Reading))
        scope.launch {
            val next =
                readOneBaby(open, refused = { ImportState(message = it) }) { file ->
                    val logged = table.logged(context.familyId, context.childId)
                    val summary = Plan(file, context, table.known(context.familyId)).summary(logged, zone())
                    if (mine == turn) read = Read(file, context)
                    ImportState(ImportStep.Summary(summary))
                }
            if (mine == turn) show(next)
        }
    }

    /** The parent's answer for the bottles that do not say which milk they held. */
    fun answer(milk: LoggedMilk) = steps.change { it.copy(milk = milk) }

    /** Whether to [leave] out the likely double [id], as the summary does at first, or to add it as well. */
    fun leaveOut(
        id: String,
        leave: Boolean,
    ) = steps.change { it.copy(separate = if (leave) it.separate - id else it.separate + id) }

    /** Saves what the summary shows. */
    fun save() {
        val shown = (state.value.step as? ImportStep.Summary)?.takeIf { it.summary.canSave }
        val file = read
        if (shown == null || file == null) return
        if (file.context.sameAs(current.value)) save(file, shown) else start(FAMILY_CHANGED)
    }

    private fun save(
        read: Read,
        shown: ImportStep.Summary,
    ) {
        val mine = turn
        show(ImportState(ImportStep.Saving))
        scope.launch {
            val next =
                try {
                    // Looked up again: the other parent's import may have arrived since the summary.
                    val plan = Plan(read.file, read.context, table.known(read.context.familyId))
                    val changes = plan.changes(newImportId(), now(), shown.summary)
                    // The parent may have signed out meanwhile, which clears this phone.
                    if (read.context.sameAs(current.value)) {
                        table.save(changes)
                        val leftOut = plan.fresh(shown.summary.leaving)
                        val done = ImportStep.Done(changes.rows.size, plan.comingBack, leftOut, read.file.savedCopy)
                        ImportState(done)
                    } else {
                        ImportState(message = FAMILY_CHANGED)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (
                    @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
                ) {
                    HandledFailures.tell(failed)
                    ImportState(shown, NOT_SAVED)
                }
            if (mine == turn) show(next)
        }
    }

    /** Hides everything the import brought in, on every phone of the family. */
    fun undo(importId: String) = setUndone(importId, now().toString())

    fun bringBack(importId: String) = setUndone(importId, null)

    /** Back to choosing a file: when the parent leaves the screen, or signs out. */
    fun forget() = start(message = null)

    private fun start(message: String?) {
        turn++
        read = null
        show(ImportState(message = message))
    }

    private fun setUndone(
        importId: String,
        at: String?,
    ) {
        scope.launch {
            try {
                table.setUndone(importId, at)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (
                @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
            ) {
                HandledFailures.tell(failed)
                steps.update { it.copy(message = NOT_CHANGED) }
            }
        }
    }

    private fun show(state: ImportState) {
        steps.value = state
    }
}

private fun MutableStateFlow<ImportState>.change(change: (ImportSummary) -> ImportSummary) =
    update { state ->
        (state.step as? ImportStep.Summary)?.let { ImportState(ImportStep.Summary(change(it.summary))) } ?: state
    }

/** What [use] makes of the file [open] gives, or what [refused] makes of the reason it can't be used. */
internal suspend fun <T> readOneBaby(
    open: suspend () -> ImportFile,
    refused: (String) -> T,
    use: suspend (ImportFile) -> T,
): T =
    try {
        val file = open()
        if (file.babies > 1) refused(SEVERAL_BABIES) else use(file)
    } catch (_: PhotoChosen) {
        refused(A_PHOTO)
    } catch (_: IllegalArgumentException) {
        refused(NOT_AN_EXPORT)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (
        @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
    ) {
        HandledFailures.tell(failed)
        refused(UNREADABLE)
    }

/** [file] set against what the family already has ([known], see [ImportTable.known]). */
private class Plan(
    private val file: ImportFile,
    private val context: LogContext,
    private val known: Map<String, String?>,
) {
    // Which milk an unsaid bottle held changes neither its id nor the counts.
    private val all = file.rows(context, importId = "", LoggedMilk.FORMULA, known.keys)
    private val inFile = all.ids.toSet()
    private val undone = all.ids.mapNotNull(known::get)

    /** The undone imports this file's records belong to. */
    private val bringBack: Set<String> = undone.toSet()

    /** How many records those imports hold, in this file or not: an import comes back whole. */
    val comingBack: Int = known.values.count { it in bringBack }

    private fun fresh(
        importId: String,
        milk: LoggedMilk?,
    ): ImportedRows = file.rows(context, importId, milk, known.keys).without(known.keys)

    /** What saving writes as the import [importId], [at] this moment, with the parent's answers in [summary]. */
    fun changes(
        importId: String,
        at: Instant,
        summary: ImportSummary,
    ): ImportChanges {
        val rows = fresh(importId, summary.milk).without(summary.leaving)
        val batch = ImportBatch(importId, context.familyId, context.authorId, at.toString()).takeIf { rows.size > 0 }
        return ImportChanges(batch, rows, bringBack)
    }

    /** How many of [ids] are still new here. */
    fun fresh(ids: Set<String>): Int = (ids - known.keys).size

    /** What the file holds that is new, some of it perhaps [logged] already in this app too. */
    fun summary(
        logged: List<EntryRow>,
        zone: ZoneId,
    ): ImportSummary {
        val fresh = all.without(known.keys)
        val unsaid = fresh.ids - fresh("", milk = null).ids.toSet()
        // The file tells its own records apart, so one that it has too is no double of another.
        val others = logged.filterNot { it.id in inFile }
        val byType = fresh.entries.groupingBy { it.type }.eachCount()
        val counts = KINDS.map { (type, label) -> label to (byType[type] ?: 0) } + fresh.others
        return ImportSummary(
            babyInFile = file.baby,
            counts = counts.filter { it.second > 0 },
            alreadyHere = all.size - fresh.size - undone.size,
            comingBack = comingBack,
            leftOut = all.leftOut.toList().sortedByDescending { it.second },
            photos = file.photos,
            unsaidMilk = unsaid.size,
            doubles = likelyDoubles(fresh.entries, others, context, zone, unsaid.toSet()),
            savedCopy = file.savedCopy,
            notInFile = comingBack - undone.size,
        )
    }
}

private val ImportedRows.ids get() = entries.map { it.id } + memories.map { it.id } + health.map { it.id }

private val ImportedRows.size get() = entries.size + memories.size + health.size

/** The counts of what is not an entry. */
private val ImportedRows.others get() = listOf("Memories" to memories.size, "Allergies and conditions" to health.size)

private fun ImportedRows.without(ids: Set<String>) =
    copy(
        entries = entries.filterNot { it.id in ids },
        memories = memories.filterNot { it.id in ids },
        health = health.filterNot { it.id in ids },
    )

/** The kinds of entry as the summary lists them. */
private val KINDS =
    listOf(
        "bottle" to "Bottles",
        "breastfeed" to "Breastfeeds (each side counted)",
        "solids" to "Solids",
        "nappy" to "Nappies",
        "medicine" to "Medicines",
        "temperature" to "Temperatures",
        "vaccine" to "Vaccines",
        "growth" to "Growth",
        "cream" to "Creams",
    )
