package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.RunningFeed
import com.alezenonos.nestbaby.logbook.gapText
import com.alezenonos.nestbaby.logbook.timeText
import com.alezenonos.nestbaby.logbook.timerText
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

/** Today at a glance: a running feed, the day's counts and the latest entries. */
@Composable
internal fun TodayScreen(
    shown: Shown,
    memories: List<Memory>,
    onOpenFeed: () -> Unit,
    onOpen: (Entry) -> Unit,
) {
    val (now, book, feed) = shown
    LazyColumn(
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
        if (feed != null) {
            item { RunningFeedCard(feed, now, onOpenFeed) }
        }
        item { StatGrid(book, memories, now) }
        item { Text("Latest", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) }
        items(book.entries.take(LATEST_COUNT), key = { it.id }) { EntryRow(it) { onOpen(it) } }
    }
}

@Composable
private fun StatGrid(
    book: Logbook,
    memories: List<Memory>,
    now: LocalDateTime,
) {
    val summary = book.summary(now.toLocalDate())
    val todaysMemories = memories.filter { it.date == now.toLocalDate() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val last =
                summary.lastFeed
                    ?.let { "Last ${gapText(Duration.between(it, now).toMinutes())} ago" }
                    ?: "None yet"
            StatCard(
                "Feeds",
                R.drawable.ic_bottle,
                FeedTint,
                summary.feeds,
                "$last\nBottles ${summary.bottleMillilitres} ml",
            )
            StatCard(
                "Nappies",
                R.drawable.ic_nappy,
                NappyTint,
                summary.nappies,
                "${summary.wet} wet · ${summary.dirty} dirty",
            )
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
                health?.let { "${it.brief} ${timeText(it.at)}" } ?: "Nothing logged",
            )
            StatCard(
                "Memories",
                R.drawable.ic_star,
                MemoryTint,
                todaysMemories.size,
                todaysMemories.firstOrNull()?.title ?: "None today",
            )
        }
    }
}

@Composable
private fun RunningFeedCard(
    feed: RunningFeed,
    now: LocalDateTime,
    onOpen: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Teal, RoundedCornerShape(18.dp))
                .clickable(onClick = onOpen)
                .padding(horizontal = 16.dp, vertical = 14.dp),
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
            Text("Started ${timeText(feed.began)} by you", color = Color.White, fontSize = 13.sp)
        }
        Text(
            timerText(Duration.between(feed.began, now).seconds),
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
    detail: String,
) {
    Card(modifier = Modifier.weight(1f)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon, tint, size = 32.dp)
                Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(count.toString(), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(detail, fontSize = 13.sp, color = Muted, lineHeight = 18.sp, minLines = 2)
        }
    }
}
