package com.alezenonos.nestbaby.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryStore
import com.alezenonos.nestbaby.logbook.FeedTimer
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.quicklog.LogKind
import com.alezenonos.nestbaby.quicklog.SheetKinds
import com.alezenonos.nestbaby.quicklog.nextBottle
import com.alezenonos.nestbaby.quicklog.savedText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What one tap on the + sheet does: saves in [store] and says so in [messages], with Undo and a way to
 * change the entry ([onChange] gets its id), or starts [timer].
 * [kinds] is what this phone's sheet leaves out; without it nothing can be left out.
 */
internal class QuickLog(
    private val store: EntryStore,
    val timer: FeedTimer,
    val messages: SnackbarHostState,
    private val scope: CoroutineScope,
    val kinds: SheetKinds?,
    private val onChange: (String) -> Unit,
) {
    /** Saves [entry]; [message] tells the parent what was saved. */
    fun save(
        entry: Entry,
        message: String,
    ) {
        store.add(entry)
        // The store writes in order, so an Undo always comes after the save, even before it has uploaded.
        scope.launch { if (messages.showSaved(message) { onChange(entry.id) }) store.delete(entry.id) }
    }
}

/**
 * The + sheet over the tabs, or with a [card] the short one of that card on Today; whatever is tapped on it
 * closes it, except choosing what it offers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LogSheetHost(
    shown: Shown,
    actions: MainActions,
    card: Category? = null,
) {
    val (now, book) = shown
    val quick = actions.quick
    val kinds = quick.kinds
    val close = { actions.onOver(null) }
    val buttons =
        SheetActions(
            onBottle = { millilitres ->
                close()
                book.nextBottle(millilitres, now).let { quick.save(it, savedText(it)) }
            },
            onNappy = { kind ->
                close()
                Entry.Nappy(now, YOU, kind, rash = false).let { quick.save(it, savedText(it)) }
            },
            onSide = { side ->
                close()
                actions.feedActions.onOpen(quick.timer.start(side, now))
            },
            onTurn = kinds?.let { it::turn },
            onForm = { choice ->
                close()
                actions.onForm(choice)
            },
        )
    // Fully open: at half height the last row of choices (Vaccine) sat below the screen edge.
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        val sheet = LogSheet(now, book, shown.guest, quick.hiddenKinds())
        if (card == null) LogSheetContent(sheet, buttons) else CardSheetContent(card, sheet, buttons)
    }
}

/** The kinds switched off on this phone. */
@Composable
internal fun QuickLog.hiddenKinds(): Set<LogKind> =
    kinds
        ?.hidden
        ?.collectAsState()
        ?.value
        .orEmpty()

/** The timer over [store]; a [guest]'s works only over their own feeds. */
@Composable
internal fun feedTimer(
    store: EntryStore,
    guest: Boolean,
): FeedTimer {
    val timer = remember(store, guest) { FeedTimer(store, ownOnly = guest) }
    // Not only while a screen asks: the other parent may delete the feed with this app out of sight.
    LaunchedEffect(timer) { store.book.collect(timer::seen) }
    return timer
}
