package com.alezenonos.nestbaby.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryStore
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.RunningFeed
import com.alezenonos.nestbaby.logbook.SampleBaby
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.ageText
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.medicineNames
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.logbook.sampleMemories
import com.alezenonos.nestbaby.logbook.vaccineNames
import com.alezenonos.nestbaby.reminders.ReminderScheduler
import com.alezenonos.nestbaby.reminders.ReminderTap
import com.alezenonos.nestbaby.ui.theme.Muted
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.time.LocalDateTime

private const val TICK_MILLIS = 1_000L

/** What the tabs show: the time, the log, any feed being timed and the signed-in parent's family. */
internal data class Shown(
    val now: LocalDateTime,
    val book: Logbook,
    val feed: RunningFeed?,
    val family: FamilyTab? = null,
)

/**
 * What the app opens on: the [tab], and a [feed] already being timed; tests and previews set these. [taps]
 * are reminders the parent tapped: each opens the + sheet's feed choices or the nappy form.
 */
class Start(
    val tab: Tab = Tab.TODAY,
    val feed: RunningFeed? = null,
    val taps: Flow<ReminderTap> = emptyFlow(),
)

/**
 * Where the app keeps entries: the [store], and messages about changes the server refused ([refusals]),
 * shown briefly at the bottom of the screen. [reminders], when there are any, is told when a feed is being
 * timed; it follows the entries itself.
 */
class Logging(
    val store: EntryStore,
    val refusals: Flow<String> = emptyFlow(),
    val reminders: ReminderScheduler? = null,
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
    var now by remember { mutableStateOf(clock()) }
    if (ticking) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(TICK_MILLIS)
                now = clock()
            }
        }
    }
    // Without a [store] the app shows sample entries, saveable so they survive rotation but not closing the app.
    // An open form or entry and a running feed are saveable either way.
    val sample = rememberSaveable(saver = storeSaver) { InMemoryEntryStore(sampleLogbook(clock())) }
    val active = logging?.store ?: sample
    val refusals = logging?.refusals ?: emptyFlow()
    val book by active.book.collectAsState()
    var tab by rememberSaveable { mutableStateOf(start.tab) }
    var form by rememberSaveable { mutableStateOf<LogChoice?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var feed by rememberSaveable { mutableStateOf(start.feed) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val scheduler = logging?.reminders
    LaunchedEffect(scheduler, feed != null) { scheduler?.feedRunning(feed != null) }
    // A tapped reminder opens its form over whatever was open; a feed being timed carries on.
    LaunchedEffect(start.taps) {
        start.taps.collect { tap ->
            opened = null
            form = LogChoice.NAPPY.takeIf { tap == ReminderTap.NAPPY }
            picking = tap == ReminderTap.FEED
        }
    }

    val shown = Shown(now, book, feed, family)
    val open = form
    val entry = opened?.let(book::find)
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(refusals) { refusals.collect { snackbar.showSnackbar(it) } }
    Box(Modifier.fillMaxSize()) {
        when {
            open != null -> {
                BackHandler { form = null }
                FormHost(open, shown, onFeed = { feed = it }) { saved ->
                    saved.forEach(active::add)
                    if (saved.isNotEmpty()) tab = Tab.TODAY
                    form = null
                }
            }
            entry != null -> EntryHost(entry, shown, active) { opened = null }
            else -> {
                val actions = MainActions({ tab = it }, { form = it }, { opened = it.id }, { picking = it })
                MainScreen(tab, shown, picking, actions)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

private val storeSaver = Saver<InMemoryEntryStore, Logbook>(save = { it.book.value }, restore = ::InMemoryEntryStore)

/** A screen over the whole app, kept clear of the status bar, navigation bar and keyboard (edge to edge). */
@Composable
internal fun FullScreen(content: @Composable () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) { content() }
    }
}

/** An opened entry: its own screen, or its form while it is being edited. [onClose] goes back to the tabs. */
@Composable
private fun EntryHost(
    entry: Entry,
    shown: Shown,
    store: EntryStore,
    onClose: () -> Unit,
) {
    var editing by rememberSaveable(entry.id) { mutableStateOf(false) }
    // The entry as the edit began, so only what this parent changed is saved. Lost on rotation, when the
    // store compares with the entry on show instead.
    var original by remember(entry.id) { mutableStateOf<Entry?>(null) }
    FullScreen {
        if (editing) {
            BackHandler { editing = false }
            EditForm(original ?: entry, shown, onBack = { editing = false }) { edited ->
                store.update(edited, by = YOU, original = original)
                editing = false
            }
        } else {
            BackHandler(onBack = onClose)
            EntryScreen(entry, onBack = onClose, onEdit = {
                original = entry
                editing = true
            }, onDelete = {
                store.delete(entry.id)
                onClose()
            })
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
        is Entry.Solids -> SolidsScreen(entry, now, book, onBack, onSave)
        is Entry.Nappy -> NappyScreen(entry, now, onBack, onSave)
        is Entry.Medicine -> MedicineScreen(entry, now, book.medicineNames(), onBack, onSave)
        is Entry.Temperature -> TemperatureScreen(entry, now, onBack, onSave)
        is Entry.Vaccine -> VaccineScreen(entry, now, book.vaccineNames(), onBack, onSave)
    }
}

@Composable
private fun FormHost(
    open: LogChoice,
    shown: Shown,
    onFeed: (RunningFeed?) -> Unit,
    onDone: (saved: List<Entry>) -> Unit,
) {
    val (now, book, feed) = shown
    val onClose = { onDone(emptyList()) }
    FullScreen {
        when (open) {
            LogChoice.BOTTLE -> BottleScreen(null, now, book, onClose) { onDone(listOf(it)) }
            LogChoice.NAPPY -> NappyScreen(null, now, onClose) { onDone(listOf(it)) }
            LogChoice.BREASTFEED -> BreastfeedScreen(null, now, onClose) { onDone(listOf(it)) }
            LogChoice.SOLIDS -> SolidsScreen(null, now, book, onClose) { onDone(listOf(it)) }
            LogChoice.MEDICINE -> MedicineScreen(null, now, book.medicineNames(), onClose) { onDone(listOf(it)) }
            LogChoice.TEMPERATURE -> TemperatureScreen(null, now, onClose) { onDone(listOf(it)) }
            LogChoice.VACCINE -> VaccineScreen(null, now, book.vaccineNames(), onClose) { onDone(listOf(it)) }
            LogChoice.TIMER ->
                FeedTimerScreen(
                    now = now,
                    feed = feed,
                    onBack = onClose,
                    onSide = { side -> onFeed(feed?.switchTo(side, now) ?: RunningFeed(now, side)) },
                    onFinish = { keep ->
                        val finished = feed?.finish(now).orEmpty()
                        onFeed(null)
                        onDone(if (keep) finished else emptyList())
                    },
                )
        }
    }
}

/** What the main screen's taps do: change tab, open a form or an entry, or show or hide the + sheet. */
private class MainActions(
    val onTab: (Tab) -> Unit,
    val onForm: (LogChoice) -> Unit,
    val onOpen: (Entry) -> Unit,
    val onPicking: (Boolean) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(
    tab: Tab,
    shown: Shown,
    picking: Boolean,
    actions: MainActions,
) {
    val (now, book) = shown
    val onForm = actions.onForm
    val onOpen = actions.onOpen
    Scaffold(
        topBar = { Header(tab, now, shown.family?.view) },
        bottomBar = { BottomBar(tab, actions.onTab) },
        floatingActionButton = { if (tab == Tab.TODAY || tab == Tab.TIMELINE) AddButton { actions.onPicking(true) } },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (tab) {
                Tab.TODAY -> {
                    val openFeed = { onForm(LogChoice.TIMER) }
                    TodayScreen(shown, sampleMemories, onOpenFeed = openFeed, onOpen = onOpen)
                }
                Tab.TIMELINE -> TimelineScreen(book, now.toLocalDate(), onOpen)
                Tab.MEMORIES -> MemoriesScreen(sampleMemories)
                Tab.FAMILY -> FamilyScreen(shown.family)
            }
        }
    }
    if (picking) {
        ModalBottomSheet(
            onDismissRequest = { actions.onPicking(false) },
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            LogSheetContent { choice ->
                actions.onPicking(false)
                onForm(choice)
            }
        }
    }
}

@Composable
private fun BottomBar(
    tab: Tab,
    onTab: (Tab) -> Unit,
) {
    NavigationBar(containerColor = Color.White) {
        Tab.entries.forEach { t ->
            NavigationBarItem(
                selected = t == tab,
                onClick = { onTab(t) },
                icon = { Icon(painterResource(t.icon), contentDescription = null) },
                label = { Text(t.label) },
            )
        }
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    FloatingActionButton(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = Color.White,
        modifier = Modifier.size(64.dp),
    ) {
        Icon(painterResource(R.drawable.ic_plus), contentDescription = "Log something", modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun Header(
    tab: Tab,
    now: LocalDateTime,
    family: FamilyView?,
) {
    val today = now.toLocalDate()
    val babyName = family?.childName ?: SampleBaby.NAME
    val born = family?.birthDate ?: SampleBaby.born
    Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 36.dp, bottom = 8.dp)) {
        Row(
            modifier = Modifier.height(40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val title = if (tab == Tab.TODAY) babyName else tab.label
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            if (tab == Tab.TODAY) {
                Icon(
                    painterResource(R.drawable.ic_cloud),
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(18.dp),
                )
                Text("On this phone", fontSize = 13.sp, color = Muted)
            }
        }
        if (tab == Tab.TODAY) {
            val day =
                today.dayOfWeek.name
                    .lowercase()
                    .replaceFirstChar { it.uppercase() }
            Text("${ageText(born, today)} · $day ${dateText(today)}", fontSize = 14.sp, color = Muted)
        }
    }
}
