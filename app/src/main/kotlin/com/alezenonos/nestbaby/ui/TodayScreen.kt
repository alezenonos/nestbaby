package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.askStillFeeding
import com.alezenonos.nestbaby.logbook.changeableBy
import com.alezenonos.nestbaby.logbook.dayText
import com.alezenonos.nestbaby.logbook.feedBegan
import com.alezenonos.nestbaby.logbook.growth
import com.alezenonos.nestbaby.logbook.lastCream
import com.alezenonos.nestbaby.logbook.onToday
import com.alezenonos.nestbaby.logbook.openFeeds
import com.alezenonos.nestbaby.logbook.timeText
import com.alezenonos.nestbaby.logbook.timerText
import com.alezenonos.nestbaby.night.nightToRate
import com.alezenonos.nestbaby.sync.HeldChanges
import com.alezenonos.nestbaby.ui.night.MorningCard
import com.alezenonos.nestbaby.ui.night.PlanCard
import com.alezenonos.nestbaby.ui.reports.LocalReports
import com.alezenonos.nestbaby.ui.reports.ReportsCard
import com.alezenonos.nestbaby.ui.theme.NappyTint
import com.alezenonos.nestbaby.ui.theme.OnTeal
import com.alezenonos.nestbaby.ui.theme.Teal
import java.time.Duration
import java.time.LocalDateTime

private const val LATEST_COUNT = 3

/** What a running feed's card can do: open its timer, stop it now, or set when it ended. */
internal class FeedCardActions(
    val onOpen: (Entry.Breastfeed) -> Unit,
    val onStop: (Entry.Breastfeed) -> Unit,
    val onSetEnd: (Entry.Breastfeed) -> Unit,
)

/**
 * Today at a glance: every feed being timed in the family, the care the baby needs now, the last feed and the
 * day's counts, and the latest entries.
 */
@Composable
internal fun TodayScreen(
    shown: Shown,
    feedActions: FeedCardActions,
    onOpen: (Entry) -> Unit,
    actions: TodayActions = TodayActions(),
) {
    val (now, book) = shown
    val access = LocalReports.current
    val asking =
        access != null &&
            !shown.guest &&
            access.reports.state
                .collectAsState()
                .value.asking
    val list = rememberLazyListState()
    val held = shown.sync?.held
    // The list keeps its place when a card appears above it, which would hide this one.
    LaunchedEffect(held != null) { if (held != null) list.scrollToItem(0) }
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxWidth(),
        contentPadding =
            androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = 96.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        held?.let { item { HeldChangesCard(it) } }
        items(book.openFeeds(), key = { "timer-${it.id}" }) { feed ->
            // A guest watches a feed someone else is timing; only its own can be opened or stopped.
            RunningFeedCard(feed, book.feedBegan(feed), now, feedActions.takeIf { feed.changeableBy(shown.guest) })
        }
        if (shown.guest) item { AllergiesCard(shown.health, shown.syncedAt, now) }
        items(shown.health.onToday(shown.guest), key = { "care-${it.id}" }) { item ->
            ConditionCareCard(item, book.lastCream(item.cream), now) { actions.onCream(item.cream) }
        }
        if (access != null && asking) item { ReportsCard(access.onOpen, access.reports::choose) }
        shown.nights?.takeUnless { shown.guest }?.let { nightCards(it, now) }
        item { DayCards(shown, actions) }
        if (book.growth().isNotEmpty()) item { GrowthCard(book, actions.onGrowth) }
        item { Text("Latest", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) }
        items(book.entries.take(LATEST_COUNT), key = { it.id }) { entry ->
            // Without its day, last night's "23:38" reads like tonight.
            val day = entry.at.toLocalDate().takeIf { it != now.toLocalDate() }
            EntryRow(entry, day?.let { dayText(it, now.toLocalDate()) }) { onOpen(entry) }
        }
    }
}

/** How the night was, asked in the morning, and what there is to ask about the plan. */
private fun LazyListScope.nightCards(
    nights: NightAnswers,
    now: LocalDateTime,
) {
    nightToRate(now)?.let { rated ->
        item { MorningCard(rated, nights.efforts) { nights.onRate(rated, it) } }
    }
    nights.ask?.let { item { PlanCard(it, nights.onPlan) } }
}

/** Says that changes wait on this phone, for as long as they do. */
@Composable
private fun HeldChangesCard(held: HeldChanges) {
    Card(modifier = Modifier.fillMaxWidth(), color = NappyTint.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(held.title, color = NappyTint.foreground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(held.text, color = NappyTint.foreground, fontSize = 15.sp)
        }
    }
}

@Composable
private fun RunningFeedCard(
    feed: Entry.Breastfeed,
    began: LocalDateTime,
    now: LocalDateTime,
    actions: FeedCardActions?,
) {
    val tap = actions?.let { Modifier.clickable { it.onOpen(feed) } } ?: Modifier
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Teal, RoundedCornerShape(18.dp))
                .then(tap)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FeedCardTop(feed, began, now)
        if (actions != null && askStillFeeding(began, now)) {
            Text("Still feeding?", color = OnTeal, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CardChoice("Stop now", Modifier.weight(1f)) { actions.onStop(feed) }
                CardChoice("Set the end time", Modifier.weight(1f)) { actions.onSetEnd(feed) }
            }
        }
    }
}

@Composable
private fun CardChoice(
    label: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = OnTeal),
        border = BorderStroke(1.dp, OnTeal),
    ) {
        Text(label, fontSize = 14.sp)
    }
}

@Composable
private fun FeedCardTop(
    feed: Entry.Breastfeed,
    began: LocalDateTime,
    now: LocalDateTime,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_breastfeed),
            contentDescription = null,
            tint = OnTeal,
            modifier = Modifier.size(26.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Feed in progress · ${feed.side.label} side",
                color = OnTeal,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text("Started ${timeText(began)} by ${byText(feed.by)}", color = OnTeal, fontSize = 13.sp)
        }
        Text(
            timerText(Duration.between(began, now).seconds),
            color = OnTeal,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
