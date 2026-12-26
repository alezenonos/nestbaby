package com.alezenonos.nestbaby.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.exporting.CopyFlow
import com.alezenonos.nestbaby.family.BabyCorrection
import com.alezenonos.nestbaby.importing.ImportFlow
import com.alezenonos.nestbaby.logbook.AlbumMonth
import com.alezenonos.nestbaby.logbook.CurveChoice
import com.alezenonos.nestbaby.logbook.DueDate
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryStore
import com.alezenonos.nestbaby.logbook.FeedTimer
import com.alezenonos.nestbaby.logbook.FestiveSettings
import com.alezenonos.nestbaby.logbook.HealthItem
import com.alezenonos.nestbaby.logbook.HealthProfile
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.InMemoryMemoryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.MemoryStore
import com.alezenonos.nestbaby.logbook.PhoneSaves
import com.alezenonos.nestbaby.logbook.SampleBaby
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.ageText
import com.alezenonos.nestbaby.logbook.album
import com.alezenonos.nestbaby.logbook.changeableBy
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.feedBegan
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.logbook.sampleMemories
import com.alezenonos.nestbaby.logbook.withId
import com.alezenonos.nestbaby.night.Effort
import com.alezenonos.nestbaby.night.NightPlan
import com.alezenonos.nestbaby.night.NightPlans
import com.alezenonos.nestbaby.night.PlanAsk
import com.alezenonos.nestbaby.photos.OldPhotos
import com.alezenonos.nestbaby.photos.PhotoStore
import com.alezenonos.nestbaby.photos.SavedPhotosFlow
import com.alezenonos.nestbaby.quicklog.SheetKinds
import com.alezenonos.nestbaby.reminders.ReminderScheduler
import com.alezenonos.nestbaby.reminders.ReminderTap
import com.alezenonos.nestbaby.reports.left
import com.alezenonos.nestbaby.sync.SyncNews
import com.alezenonos.nestbaby.ui.exporting.copyReminder
import com.alezenonos.nestbaby.ui.printing.StudioSaver
import com.alezenonos.nestbaby.ui.printing.canPrint
import com.alezenonos.nestbaby.ui.reports.LocalReports
import com.alezenonos.nestbaby.ui.theme.CardFill
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.OnTeal
import com.alezenonos.nestbaby.ui.theme.Teal
import com.alezenonos.nestbaby.ui.theme.tealButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import java.time.LocalDate
import java.time.LocalDateTime

private const val TICK_MILLIS = 1_000L

/**
 * What the tabs show: the time, the log (feeds being timed included), the signed-in parent's family,
 * what the header says about sync and the memories, newest first. [curves] saves which growth curves the
 * baby has. [photos] are the memories' photos; null hides photos. [health] is the baby's health profile, as
 * far as this phone gets it, and [syncedAt] when the phone last finished a sync. [studio] makes files for a print
 * studio; null hides that. [nights] is how each night went, null while the parents have no night plan.
 */
internal data class Shown(
    val now: LocalDateTime,
    val book: Logbook,
    val family: FamilyTab? = null,
    val sync: SyncNews? = null,
    val memories: List<Memory> = emptyList(),
    val curves: CurveChoice? = null,
    val photos: ShownPhotos? = null,
    val health: List<HealthItem> = emptyList(),
    val syncedAt: LocalDateTime? = null,
    val studio: StudioSaver? = null,
    val nights: NightAnswers? = null,
) {
    /** Whether the signed-in member is a guest: no memories, and only their own entries to change. */
    val guest get() = family?.view?.isGuest == true

    /** When the baby was born. */
    val born: LocalDate get() = family?.view?.birthDate ?: SampleBaby.born

    /** The baby's name. */
    val babyName: String get() = family?.view?.childName ?: SampleBaby.NAME

    /** What a dirty nappy's photo goes by; null for a guest, who neither adds one nor hears of it. */
    val nappyPhotos: ShownPhotos? get() = photos.takeUnless { guest }

    /** The other parent's name; null when there is none. */
    val otherParent: String?
        get() = family?.view?.run { members.firstOrNull { !it.isGuest && it.userId != userId }?.displayName }

    /** The memories, month by month. */
    fun album(): List<AlbumMonth> = memories.album(babyName, born, now.toLocalDate())

    /** What the Memories tab shows. */
    fun page() = ShownAlbum(album(), born, family?.copyReminder(now.toLocalDate()))
}

/**
 * What the app opens on: the [tab], which tests and previews set. [taps] are reminders the parent tapped:
 * each opens the + sheet's feed choices or the nappy form.
 */
class Start(
    val tab: Tab = Tab.TODAY,
    val taps: Flow<ReminderTap> = emptyFlow(),
)

/**
 * Where the app keeps entries: the [store], what Today says about sync ([sync]), and messages about
 * changes the server refused ([refusals]), shown briefly at the bottom of the screen. [phone] is what this
 * phone alone keeps.
 * [memories] keeps the memories; without it the app shows the sample memories. [parents] is
 * what only a parent does.
 */
class Logging(
    val store: EntryStore,
    val refusals: Flow<String> = emptyFlow(),
    val phone: PhoneSettings? = null,
    val sync: StateFlow<SyncNews?>? = null,
    val memories: MemoryStore? = null,
    val parents: ParentTools? = null,
) {
    /** This phone's reminders, which follow the entries themselves. */
    val reminders get() = phone?.reminders

    /** The memories' and nappies' photos; null hides photos. */
    val photos get() = parents?.photos

    /** The same with its entries kept by [store]. */
    internal fun over(store: EntryStore) = Logging(store, refusals, phone, sync, memories, parents)
}

/**
 * What is set on this phone for its parent alone: the [reminders], and the [kinds] its + sheet leaves out.
 * Without [kinds] nothing can be left out. [saves] is what the phone could not save, which the app then says, and
 * [oldPhotos] whether to ask about old nappy photos.
 */
class PhoneSettings(
    val reminders: ReminderScheduler? = null,
    val kinds: SheetKinds? = null,
    val saves: PhoneSaves? = null,
    val oldPhotos: OldPhotos? = null,
)

/**
 * How each night went, by the day it began; [onRate] keeps an answer. [ask] is what there is to ask about the plan,
 * and [onPlan] keeps the plan its answer leaves.
 */
internal class NightAnswers(
    val efforts: Map<LocalDate, Effort>,
    val onRate: (LocalDate, Effort) -> Unit = { _, _ -> },
    val ask: PlanAsk? = null,
    val onPlan: (NightPlan) -> Unit = {},
)

/**
 * What a guest cannot do: bring in history, save a copy of the log, change what is known about the [baby], and
 * keep [photos] on memories and nappies, [savedPhotos] from another app too. [nights] is the parents' night plan.
 */
class ParentTools(
    val imports: ImportFlow,
    val copies: CopyFlow,
    val baby: BabyTools,
    val photos: PhotoStore?,
    val savedPhotos: SavedPhotosFlow?,
    val nights: NightPlans,
) {
    /** Makes files for a print studio. */
    internal val studio = StudioSaver()

    /** Closes what these tools have open, for a screen that has to show at once. */
    internal fun leave() {
        copies.leave()
        studio.interrupt()
        savedPhotos?.leave()
    }

    /** Leaves nothing of the last parent's files for the next one. */
    fun forget() {
        imports.forget()
        copies.forget()
        savedPhotos?.forget()
        studio.forget()
    }
}

/**
 * What the parents keep about the baby itself: which growth curves to draw, the name and birth date, and the
 * [health] profile, which holds only what is shared on a guest's phone. [due] is for a baby born early.
 * [festive] says which touches the memory form suggests.
 */
class BabyTools(
    val curves: CurveChoice,
    val correction: BabyCorrection,
    val health: HealthProfile,
    val due: DueDate,
    val festive: FestiveSettings,
    /** When this phone last finished a sync, so a guest sees how old what is shared may be. */
    val syncedAt: StateFlow<LocalDateTime?>,
)

/**
 * The app: tabs, the + sheet, the logging forms and the Entry screen, over [logging]'s entries, or over
 * sample entries held in memory when there is none.
 *
 * [clock] gives the current time; screenshot tests pass a fixed one. [ticking] refreshes it every
 * second so timers move; tests turn it off. [family] is the signed-in parent's real family; without
 * it the header and the Family tab show the sample.
 */
@Composable
fun NestBabyApp(
    clock: () -> LocalDateTime = LocalDateTime::now,
    ticking: Boolean = true,
    start: Start = Start(),
    family: FamilyTab? = null,
    logging: Logging? = null,
) {
    val now = currentTime(clock, ticking)
    // Without a [store] the app shows sample entries, saveable so they survive rotation but not closing the app.
    // An open form or entry is saveable either way. A feed being timed is an entry, kept by the store.
    val sample = rememberSaveable(saver = storeSaver) { InMemoryEntryStore(sampleLogbook(clock())) }
    val active = logging?.store ?: sample
    val sampleMemoryStore = rememberSaveable(saver = memorySaver) { InMemoryMemoryStore(sampleMemories) }
    val memoryStore = logging?.memories ?: sampleMemoryStore
    val memories by memoryStore.memories.collectAsState()
    val book by active.book.collectAsState()
    var tab by rememberSaveable { mutableStateOf(start.tab) }
    var form by rememberSaveable { mutableStateOf<LogChoice?>(null) }
    var over by rememberSaveable { mutableStateOf<Over?>(null) }
    var timed by rememberSaveable { mutableStateOf<String?>(null) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var editOnOpen by rememberSaveable { mutableStateOf(false) }
    val timer = feedTimer(active, guest = family?.view?.isGuest == true)
    // A tapped reminder opens its form over whatever was open; a feed being timed carries on.
    OnEachTap(start.taps) { tap ->
        opened = null
        form = LogChoice.NAPPY.takeIf { tap == ReminderTap.NAPPY }
        over = Over.LOG_SHEET.takeIf { tap == ReminderTap.FEED }
    }

    val photos = shownPhotos(logging?.photos, logging?.phone?.oldPhotos)
    val shown = Shown(now, book, family, memories = memories, photos = photos).following(logging)
    val open = form
    val entry = opened?.let(book::find)
    val memory = opened?.let(memories::withId)
    // Kept here, so the album is where it was when a memory is closed.
    val album = rememberAlbumPlace()
    val snackbar = messagesOf(logging?.refusals ?: emptyFlow(), logging?.phone?.saves)
    val openId = { id: String, edit: Boolean ->
        opened = id
        editOnOpen = edit
    }
    val quick =
        QuickLog(active, timer, snackbar, rememberCoroutineScope(), logging?.phone?.kinds) { openId(it, true) }
    Box(Modifier.fillMaxSize()) {
        when {
            open != null -> {
                FormHost(open, shown, { album.add(it, memoryStore) }, Timing(timer, timed) { timed = it }) { saved ->
                    saved.forEach(active::add)
                    if (saved.isNotEmpty()) tab = Tab.TODAY
                    form = null
                }
            }
            entry != null -> EntryHost(entry, shown, active, editOnOpen) { opened = null }
            memory != null -> MemoryHost(memory, shown, memoryStore) { opened = it }
            else -> {
                val onTimer = { feed: Entry.Breastfeed ->
                    timed = feed.id
                    form = LogChoice.TIMER
                }
                val feedActions = FeedCardActions(onTimer, { timer.stop(it, now) }, { openId(it.id, true) })
                val actions =
                    MainActions({ tab = it }, { form = it }, { openId(it, false) }, { over = it }, feedActions, quick)
                MainScreen(tab, shown, over, actions, album)
            }
        }
        // Over the tabs the message sits above the + button and the tab bar instead (MainScreen).
        if (listOfNotNull(open, entry, memory).isNotEmpty()) {
            MessagesOverForms(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

/** The time from [clock], read again every second while [ticking] so timers move. */
@Composable
internal fun currentTime(
    clock: () -> LocalDateTime,
    ticking: Boolean,
): LocalDateTime {
    var now by remember { mutableStateOf(clock()) }
    if (ticking) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(TICK_MILLIS)
                now = clock()
            }
        }
    }
    return now
}

private val storeSaver = Saver<InMemoryEntryStore, Logbook>(save = { it.book.value }, restore = ::InMemoryEntryStore)

private val memorySaver =
    Saver<InMemoryMemoryStore, ArrayList<Memory>>(
        save = { ArrayList(it.memories.value) },
        restore = ::InMemoryMemoryStore,
    )

/** A screen over the whole app, kept clear of the status bar, navigation bar and keyboard (edge to edge). */
@Composable
internal fun FullScreen(content: @Composable () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) { content() }
    }
}

/**
 * An opened entry: its own screen, or its form while it is being edited; [edit] opens straight on the form.
 * [onClose] goes back to the tabs.
 */
@Composable
private fun EntryHost(
    entry: Entry,
    shown: Shown,
    store: EntryStore,
    edit: Boolean,
    onClose: () -> Unit,
) {
    // A guest can change only what they logged; anything else opens to read.
    val canChange = entry.changeableBy(shown.guest)
    var editing by rememberSaveable(entry.id) { mutableStateOf(edit && canChange) }
    // The entry as the edit began, so only what this parent changed is saved. Lost on rotation, when the
    // store compares with the entry on show instead.
    var original by remember(entry.id) { mutableStateOf(entry.takeIf { edit }) }
    var photoSeen by rememberSaveable(entry.id) { mutableStateOf(false) }
    var photoOpen by rememberSaveable(entry.id) { mutableStateOf(false) }
    val photos = shown.nappyPhotos
    val photo = photos?.of(entry.id)?.firstOrNull()
    if (photos != null && photo != null && photoOpen) {
        BackHandler { photoOpen = false }
        PhotoViewer(listOf(photo), 0, photos.art) { photoOpen = false }
        return
    }
    FullScreen {
        if (editing && canChange) {
            BackHandler { editing = false }
            EditForm(original ?: entry, shown, onBack = { editing = false }) { edited ->
                store.update(edited, by = YOU, original = original)
                editing = false
            }
        } else {
            BackHandler(onBack = onClose)
            val change =
                EntryChange(onEdit = {
                    original = entry
                    editing = true
                }, onDelete = {
                    store.delete(entry.id)
                    if (photo != null) photos.nappies.change(entry.id, removalOf(photos, entry.id))
                    onClose()
                })
            val covered =
                photo?.let {
                    val shows = @Composable {
                        NappyPhoto(it, photos.art, !photoSeen, onShow = { photoSeen = true }) { photoOpen = true }
                    }
                    EntryPhoto(shows) { photos.nappies.change(entry.id, removalOf(photos, entry.id)) }
                }
            EntryScreen(entry, onBack = onClose, change = change.takeIf { canChange }, photo = covered)
        }
    }
}

/** The form for [entry]'s kind, filled in with it. */
@Composable
private fun EditForm(
    entry: Entry,
    shown: Shown,
    onBack: () -> Unit,
    onSave: (Entry) -> Unit,
) {
    val (now, book) = shown
    when (entry) {
        is Entry.Bottle -> BottleScreen(entry, now, book, onBack, onSave)
        is Entry.Breastfeed -> BreastfeedScreen(entry, now, onBack, onSave)
        is Entry.Solids -> SolidsScreen(entry, shown, onBack, onSave)
        is Entry.Nappy -> NappyEditor(entry, shown, onBack, onSave)
        is Entry.Medicine -> MedicineScreen(entry, shown, onBack, onSave)
        is Entry.Temperature -> TemperatureScreen(entry, now, onBack, onSave)
        is Entry.Vaccine -> VaccineScreen(entry, shown, onBack, onSave)
        is Entry.Growth -> GrowthFormScreen(entry, now, shown.born, onBack, onSave)
        is Entry.Cream -> CreamScreen(entry, shown, onBack, onSave)
    }
}

/** The breastfeed timer, and the id of the open side its screen shows ([timed]), changed by [onTimed]. */
private class Timing(
    val timer: FeedTimer,
    val timed: String?,
    val onTimed: (String?) -> Unit,
)

/** The form [open]. [onDone] gets the entries to save: none when it saved for itself or was left unsaved. */
@Composable
private fun FormHost(
    open: LogChoice,
    shown: Shown,
    addMemory: (Memory) -> Unit,
    timing: Timing,
    onDone: (saved: List<Entry>) -> Unit,
) {
    val (now, book) = shown
    val access = LocalReports.current
    val onSaved = { onDone(emptyList()) }
    val onClose = {
        open.part?.let { access?.reports?.left(it) }
        onSaved()
    }
    BackHandler(onBack = onClose)
    FullScreen {
        when (open) {
            LogChoice.BOTTLE -> BottleScreen(null, now, book, onClose) { onDone(listOf(it)) }
            LogChoice.NAPPY -> NappyEditor(null, shown, onClose) { onDone(listOf(it)) }
            LogChoice.BREASTFEED -> BreastfeedScreen(null, now, onClose) { onDone(listOf(it)) }
            LogChoice.SOLIDS -> SolidsScreen(null, shown, onClose) { onDone(listOf(it)) }
            LogChoice.MEDICINE -> MedicineScreen(null, shown, onClose) { onDone(listOf(it)) }
            LogChoice.TEMPERATURE -> TemperatureScreen(null, now, onClose) { onDone(listOf(it)) }
            LogChoice.VACCINE -> VaccineScreen(null, shown, onClose) { onDone(listOf(it)) }
            LogChoice.GROWTH -> GrowthFormScreen(null, now, shown.born, onClose) { onDone(listOf(it)) }
            LogChoice.TIMER -> TimerHost(shown, timing, onSaved)
            LogChoice.MEMORY ->
                MemoryEditor(null, memoryHelp(shown), shown.photos, onClose) {
                    addMemory(it)
                    onSaved()
                }
        }
    }
}

/** The breastfeed timer over the side asked for in [timing], or any open one; [onClose] goes back. */
@Composable
private fun TimerHost(
    shown: Shown,
    timing: Timing,
    onClose: () -> Unit,
) {
    val (now, book) = shown
    val timer = timing.timer
    val feed = timer.current(book, timing.timed)
    FeedTimerScreen(
        now = now,
        open = feed?.let { OpenFeed(it, book.feedBegan(it)) },
        onBack = onClose,
        onSide = { side ->
            val current = feed?.let { timer.switch(it, side, now) } ?: timer.start(side, now)
            timing.onTimed(current.id)
        },
        onFinish = { keep ->
            feed?.let { if (keep) timer.stop(it, now) else timer.discard(it) }
            timing.onTimed(null)
            onClose()
        },
    )
}

/**
 * What the main screen's taps do: change tab, open a form, open an entry or a memory by its id, or show
 * something over the tabs (null: hide it). [quick] saves in one tap.
 */
internal class MainActions(
    val onTab: (Tab) -> Unit,
    val onForm: (LogChoice) -> Unit,
    val onOpen: (String) -> Unit,
    val onOver: (Over?) -> Unit,
    val feedActions: FeedCardActions,
    val quick: QuickLog,
)

@Composable
private fun MainScreen(
    selected: Tab,
    shown: Shown,
    over: Over?,
    actions: MainActions,
    album: AlbumPlace,
) {
    val page = pageOver(over, shown, actions)
    if (page != null) {
        page()
        return
    }
    // A guest has no Memories tab: a phone left on it by whoever used it before shows Today instead.
    val tab = selected.takeUnless { shown.guest && it == Tab.MEMORIES } ?: Tab.TODAY
    val (now, book) = shown
    val onForm = actions.onForm
    val onOpen = { entry: Entry -> actions.onOpen(entry.id) }
    val onAdd = { actions.onOver(Over.LOG_SHEET) }
    val onCream = { name: String -> actions.quick.save(Entry.Cream(now, YOU, name), "$name saved") }
    Scaffold(
        topBar = {
            val onPrint = { actions.onOver(Over.PRINT) }
            Header(tab, shown, onPrint.takeIf { canPrint() }) { onForm(LogChoice.MEMORY) }
        },
        bottomBar = { BottomBar(tab, shown.guest, actions.onTab) },
        snackbarHost = { Messages(actions.quick.messages) },
        floatingActionButton = { if (tab == Tab.TODAY || tab == Tab.TIMELINE) AddButton(onAdd) },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (tab) {
                Tab.TODAY -> {
                    val today =
                        TodayActions(
                            hidden = actions.quick.hiddenKinds(),
                            onCream = onCream,
                            onGrowth = { actions.onOver(Over.GROWTH) },
                            onAdd = { card -> actions.onOver(Over.entries.first { it.card == card }) },
                            onAddMemory = { onForm(LogChoice.MEMORY) },
                        )
                    TodayScreen(shown, actions.feedActions, onOpen, today)
                }
                Tab.TIMELINE -> {
                    val photos = timelinePhotos(shown) { actions.onOver(Over.NAPPY_PHOTOS) }
                    TimelineScreen(book, now.toLocalDate(), photos, onOpen)
                }
                Tab.MEMORIES ->
                    MemoriesScreen(shown.page(), shown.photos, album) { actions.onOpen(it.id) }
                Tab.FAMILY -> FamilyScreen(shown.family)
            }
        }
    }
    if (over == Over.LOG_SHEET || over?.card != null) LogSheetHost(shown, actions, over.card)
}

@Composable
private fun BottomBar(
    tab: Tab,
    guest: Boolean,
    onTab: (Tab) -> Unit,
) {
    NavigationBar(containerColor = CardFill) {
        // A guest gets no memories, so no tab for them.
        Tab.entries.filterNot { guest && it == Tab.MEMORIES }.forEach { t ->
            NavigationBarItem(
                selected = t == tab,
                onClick = { onTab(t) },
                icon = { Icon(painterResource(t.icon), contentDescription = null) },
                label = { Text(t.label, maxLines = 1, autoSize = fitOnOneLine(12.sp)) },
            )
        }
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    FloatingActionButton(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        containerColor = Teal,
        contentColor = OnTeal,
        modifier = Modifier.size(64.dp),
    ) {
        Icon(painterResource(R.drawable.ic_plus), contentDescription = "Log something", modifier = Modifier.size(30.dp))
    }
}

/** The top of the [tab]; [onPrint] is null on a phone that cannot print. */
@Composable
internal fun Header(
    tab: Tab,
    shown: Shown,
    onPrint: (() -> Unit)?,
    onAddMemory: () -> Unit,
) {
    val today = shown.now.toLocalDate()
    val sync = shown.sync?.label
    // The status bar's height differs between phones (taller around a camera cutout), so ask for it.
    Column(
        modifier =
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.height(40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val title = if (tab == Tab.TODAY) shown.babyName else tab.label
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            if (tab == Tab.MEMORIES) {
                if (onPrint != null && shown.memories.isNotEmpty()) {
                    IconButton(onClick = onPrint) {
                        Icon(painterResource(R.drawable.ic_print), contentDescription = "Print memories")
                    }
                }
                Button(onClick = onAddMemory, colors = tealButton()) {
                    Text("+ Memory", maxLines = 1, autoSize = fitOnOneLine(15.sp))
                }
            }
            // Only a phone that syncs says how its sync is going; the draft over sample data says nothing.
            if (tab == Tab.TODAY && sync != null) {
                Icon(
                    painterResource(R.drawable.ic_cloud),
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(18.dp),
                )
                Text(sync.text, fontSize = 13.sp, color = Muted)
            }
        }
        if (tab == Tab.TODAY) {
            val day =
                today.dayOfWeek.name
                    .lowercase()
                    .replaceFirstChar { it.uppercase() }
            Text("${ageText(shown.born, today)} · $day ${dateText(today)}", fontSize = 14.sp, color = Muted)
        }
    }
}
