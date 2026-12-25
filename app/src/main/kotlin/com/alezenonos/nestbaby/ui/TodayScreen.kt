package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.askStillFeeding
import com.alezenonos.nestbaby.logbook.changeableBy
import com.alezenonos.nestbaby.logbook.dayText
import com.alezenonos.nestbaby.logbook.feedBegan
import com.alezenonos.nestbaby.logbook.growth
import com.alezenonos.nestbaby.logbook.lastCream
import com.alezenonos.nestbaby.logbook.lastFeedText
import com.alezenonos.nestbaby.logbook.onToday
import com.alezenonos.nestbaby.logbook.openFeeds
import com.alezenonos.nestbaby.logbook.timeText
import com.alezenonos.nestbaby.logbook.timerText
import com.alezenonos.nestbaby.sync.HeldChanges
import com.alezenonos.nestbaby.ui.reports.LocalReports
import com.alezenonos.nestbaby.ui.reports.ReportsCard
import com.alezenonos.nestbaby.ui.theme.FeedTint
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.NappyTint
import com.alezenonos.nestbaby.ui.theme.Teal
import com.alezenonos.nestbaby.ui.theme.Tint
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
 * Today at a glance: every feed being timed in the family, the care the baby needs now, the day's counts and
 * the latest entries. [onCream] logs a cream, by its name, as put on now.
 */
@Composable
internal fun TodayScreen(
    shown: Shown,
    feedActions: FeedCardActions,
    onOpen: (Entry) -> Unit,
    onCream: (String) -> Unit = {},
    onGrowth: () -> Unit = {},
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
            ConditionCareCard(item, book.lastCream(item.cream), now) { onCream(item.cream) }
        }
        if (access != null && asking) item { ReportsCard(access.onOpen, access.reports::choose) }
        item { StatGrid(book, shown.memories.takeUnless { shown.guest }, now) }
        if (book.growth().isNotEmpty()) item { GrowthCard(book, onGrowth) }
        item { Text("Latest", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) }
        items(book.entries.take(LATEST_COUNT), key = { it.id }) { entry ->
            // Without its day, last night's "23:38" reads like tonight.
            val day = entry.at.toLocalDate().takeIf { it != now.toLocalDate() }
            EntryRow(entry, day?.let { dayText(it, now.toLocalDate()) }) { onOpen(entry) }
        }
    }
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
private fun StatGrid(
    book: Logbook,
    memories: List<Memory>?,
    now: LocalDateTime,
) {
    val summary = book.summary(now.toLocalDate())
    val todaysMemories = memories?.filter { it.date == now.toLocalDate() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                "Feeds",
                R.drawable.ic_bottle,
                FeedTint,
                summary.feeds,
            ) { Detail("${lastFeedText(book.lastFeed(), now)}\nBottles ${summary.bottleMillilitres} ml") }
            StatCard(
                "Nappies",
                R.drawable.ic_nappy,
                NappyTint,
                summary.nappies,
            ) { Detail("${summary.wet} wet · ${summary.dirty} dirty") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val health =
                book.entries.firstOrNull {
                    it.category == Category.HEALTH && it.at.toLocalDate() == now.toLocalDate()
                }
            StatCard(
                "Health",
                R.drawable.ic_medicine,
                HealthTint,
                summary.health,
            ) { Detail(health?.let { "${it.brief} ${timeText(it.at)}" } ?: "Nothing logged") }
            if (todaysMemories == null) {
                // A guest gets no memories: the space stays so the Health card keeps its width.
                Spacer(Modifier.weight(1f))
            } else {
                StatCard(
                    "Memories",
                    R.drawable.ic_star,
                    MemoryTint,
                    todaysMemories.size,
                ) { Detail(todaysMemories.firstOrNull()?.title ?: "None today", maxLines = 2) }
            }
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
            Text("Still feeding?", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
        border = BorderStroke(1.dp, Color.White),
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
            tint = Color.White,
            modifier = Modifier.size(26.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Feed in progress · ${feed.side.label} side",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text("Started ${timeText(began)} by ${byText(feed.by)}", color = Color.White, fontSize = 13.sp)
        }
        Text(
            timerText(Duration.between(began, now).seconds),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.StatCard(
    label: String,
    @DrawableRes icon: Int,
    tint: Tint,
    count: Int,
    detail: @Composable () -> Unit,
) {
    Card(modifier = Modifier.weight(1f)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon, tint, size = 32.dp)
                Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1, autoSize = fitOnOneLine(14.sp))
            }
            Text(count.toString(), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            detail()
        }
    }
}

/** What a [StatCard] says under its count, cut short after [maxLines]. */
@Composable
private fun Detail(
    text: String,
    maxLines: Int = Int.MAX_VALUE,
) = Text(
    text,
    fontSize = 13.sp,
    color = Muted,
    lineHeight = 18.sp,
    minLines = 2,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)
