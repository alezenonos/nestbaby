package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.changeableBy
import com.alezenonos.nestbaby.logbook.openFeeds
import com.alezenonos.nestbaby.quicklog.LogKind
import com.alezenonos.nestbaby.quicklog.cardKinds
import com.alezenonos.nestbaby.quicklog.mostLogged
import com.alezenonos.nestbaby.ui.theme.CardFill
import com.alezenonos.nestbaby.ui.theme.FeedTint
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.Ink
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.NappyTint
import com.alezenonos.nestbaby.ui.theme.Tint
import java.time.LocalDateTime

/** How a kind looks on the + sheet, and the form its button opens. */
internal class KindLook(
    @param:DrawableRes val icon: Int,
    val tint: Tint,
    val choice: LogChoice,
)

internal val LogKind.look: KindLook
    @Composable
    @ReadOnlyComposable
    get() =
        when (this) {
            LogKind.BREASTFEED -> KindLook(R.drawable.ic_breastfeed, FeedTint, LogChoice.BREASTFEED)
            LogKind.BOTTLE -> KindLook(R.drawable.ic_bottle, FeedTint, LogChoice.BOTTLE)
            LogKind.SOLIDS -> KindLook(R.drawable.ic_solids, FeedTint, LogChoice.SOLIDS)
            LogKind.NAPPY -> KindLook(R.drawable.ic_nappy, NappyTint, LogChoice.NAPPY)
            LogKind.MEDICINE -> KindLook(R.drawable.ic_medicine, HealthTint, LogChoice.MEDICINE)
            LogKind.TEMPERATURE -> KindLook(R.drawable.ic_thermometer, HealthTint, LogChoice.TEMPERATURE)
            LogKind.VACCINE -> KindLook(R.drawable.ic_vaccine, HealthTint, LogChoice.VACCINE)
            LogKind.GROWTH -> KindLook(R.drawable.ic_growth, HealthTint, LogChoice.GROWTH)
            LogKind.MEMORY -> KindLook(R.drawable.ic_star, MemoryTint, LogChoice.MEMORY)
        }

private val timerLook: KindLook
    @Composable
    @ReadOnlyComposable
    get() = KindLook(R.drawable.ic_clock, FeedTint, LogChoice.TIMER)

private const val PER_ROW = 3

/** What the + sheet shows: the log ([book]) and the time, for a parent or a [guest], without the [hidden] kinds. */
internal class LogSheet(
    val now: LocalDateTime,
    val book: Logbook,
    val guest: Boolean = false,
    val hidden: Set<LogKind> = emptySet(),
) {
    /** The kinds that can be on the sheet: a guest gets no memories. */
    val offered = LogKind.entries.filterNot { guest && it == LogKind.MEMORY }

    /** The offered kinds that are switched on. */
    val on = offered - hidden

    /** Whether a feed this member can stop is being timed. */
    val feeding get() = book.openFeeds().any { it.changeableBy(guest) }
}

/**
 * What the + sheet's buttons do: open a form ([onForm]); save a bottle of so many millilitres or a nappy at
 * once, or start the timer on a side; and show or hide a kind. Without [onTurn] nothing can be hidden.
 */
internal class SheetActions(
    val onBottle: (Int) -> Unit = {},
    val onNappy: (NappyKind) -> Unit = {},
    val onSide: (Side) -> Unit = {},
    val onTurn: ((LogKind, Boolean) -> Unit)? = null,
    val onForm: (LogChoice) -> Unit,
)

/**
 * The "What happened?" sheet: a card with quick buttons for each of the three kinds logged most, then a button
 * for everything else. "Choose" turns it into the list of what it offers.
 */
@Composable
internal fun LogSheetContent(
    sheet: LogSheet,
    actions: SheetActions,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    // Scrolls when the screen is shorter than the choices, as on a phone held sideways (#72).
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val onTurn = actions.onTurn
        if (choosing && onTurn != null) {
            ChooseKinds(sheet, onBack = { choosing = false }, onTurn = onTurn)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "What happened?",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                if (onTurn != null) TextButton(onClick = { choosing = true }) { Text("Choose", fontSize = 15.sp) }
            }
            val top =
                remember(sheet.book, sheet.now.toLocalDate(), sheet.on) {
                    sheet.book.mostLogged(sheet.now.toLocalDate(), sheet.on)
                }
            top.forEach { QuickCard(it, sheet, actions) }
            EverythingElse(sheet.on - top.toSet(), actions.onForm)
        }
    }
}

/** The short sheet behind the + on one [card] of Today: a card with quick buttons for each of its kinds. */
@Composable
internal fun CardSheetContent(
    card: Category,
    sheet: LogSheet,
    actions: SheetActions,
) {
    val today = sheet.now.toLocalDate()
    val kinds = remember(sheet.book, today, sheet.on) { sheet.book.cardKinds(card, today, sheet.on) }
    val title =
        when (card) {
            Category.FEED -> "Which feed?"
            Category.NAPPY -> "Which nappy?"
            Category.HEALTH -> "What was it?"
        }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        kinds.forEach { QuickCard(it, sheet, actions) }
    }
}

/** A button for each of [kinds], none of which has a card. The feed timer goes with breastfeeding. */
@Composable
private fun EverythingElse(
    kinds: List<LogKind>,
    onForm: (LogChoice) -> Unit,
) {
    if (kinds.isEmpty()) return
    val tiles =
        kinds.flatMap { kind ->
            val timer = ("Feed timer" to timerLook).takeIf { kind == LogKind.BREASTFEED }
            listOfNotNull(kind.label to kind.look, timer)
        }
    SectionLabel("Everything else")
    tiles.chunked(PER_ROW).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { (label, look) -> KindButton(label, look) { onForm(look.choice) } }
            repeat(PER_ROW - row.size) { Spacer(modifier = Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun RowScope.KindButton(
    label: String,
    look: KindLook,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.weight(1f).height(92.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = CardFill, contentColor = Ink),
        contentPadding = PaddingValues(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IconTile(look.icon, look.tint)
            Text(
                label,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 15.sp,
                maxLines = 1,
                autoSize = fitOnOneLine(13.sp),
            )
        }
    }
}
