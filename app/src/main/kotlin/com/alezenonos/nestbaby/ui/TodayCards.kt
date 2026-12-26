package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.DaySummary
import com.alezenonos.nestbaby.logbook.LastFeed
import com.alezenonos.nestbaby.logbook.YesterdaySoFar
import com.alezenonos.nestbaby.logbook.agoText
import com.alezenonos.nestbaby.logbook.byThisTimeText
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.feedTimeText
import com.alezenonos.nestbaby.logbook.lastFeed
import com.alezenonos.nestbaby.logbook.passed
import com.alezenonos.nestbaby.logbook.plural
import com.alezenonos.nestbaby.logbook.timeText
import com.alezenonos.nestbaby.logbook.yesterdaySoFar
import com.alezenonos.nestbaby.quicklog.LogKind
import com.alezenonos.nestbaby.quicklog.category
import com.alezenonos.nestbaby.ui.theme.FeedTint
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.NappyTint
import com.alezenonos.nestbaby.ui.theme.Tint
import java.time.LocalDateTime

private val bigSize = 27.sp

/** The room a milk or a food needs beside the time when there is no amount above it. */
private val kindRoom = 110.sp
private val besides = 12.dp

/**
 * What Today's cards do besides opening an entry: log a cream by its name as put on now, open the Growth
 * screen, and add something from a card's +. Kinds [hidden] on this phone have no +.
 */
internal class TodayActions(
    val hidden: Set<LogKind> = emptySet(),
    val onCream: (String) -> Unit = {},
    val onGrowth: () -> Unit = {},
    val onAdd: (Category) -> Unit = {},
    val onAddMemory: () -> Unit = {},
) {
    /** What the + of [card] does; null when nothing it offers is switched on. */
    fun adding(card: Category): (() -> Unit)? {
        val offers = LogKind.entries.any { it.category == card && it !in hidden }
        return { onAdd(card) }.takeIf { offers }
    }
}

/** The day's cards: the last feed, nappies and health, and for a parent the memories. */
@Composable
internal fun DayCards(
    shown: Shown,
    actions: TodayActions,
) {
    val (now, book) = shown
    val today = now.toLocalDate()
    val summary = remember(book, today) { book.summary(today) }
    val last = remember(book) { book.lastFeed() }
    val before = remember(book, now) { book.yesterdaySoFar(now) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val ago = last?.let { agoText(it.at, now, book.passed(it.first, now)) }
        LastFeedCard(last, ago, summary to before, now, actions.adding(Category.FEED))
        // Both as high as the higher one: yesterday's count can give Nappies a line more.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                "Nappies",
                R.drawable.ic_nappy,
                NappyTint,
                summary.nappies,
                StatDetail(
                    "${summary.wet} wet · ${summary.dirty} dirty",
                    "a nappy",
                    actions.adding(Category.NAPPY),
                    before.nappies?.let { byThisTimeText(it) },
                ),
            )
            val health = book.entries.firstOrNull { it.category == Category.HEALTH && it.at.toLocalDate() == today }
            val detail = health?.let { "${it.brief} ${timeText(it.at)}" } ?: "Nothing logged"
            StatCard(
                "Health",
                R.drawable.ic_medicine,
                HealthTint,
                summary.health,
                StatDetail(detail, "to health", actions.adding(Category.HEALTH)),
            )
        }
        if (!shown.guest) {
            val title = shown.memories.firstOrNull { it.date == today }?.title
            MemoriesRow(title, actions.onAddMemory.takeUnless { LogKind.MEMORY in actions.hidden })
        }
    }
}

/**
 * How long [ago] the [last] feed was and how much, readable at arm's length, over the day's totals beside
 * yesterday's.
 */
@Composable
private fun LastFeedCard(
    last: LastFeed?,
    ago: String?,
    totals: Pair<DaySummary, YesterdaySoFar>,
    now: LocalDateTime,
    onAdd: (() -> Unit)?,
) {
    val (summary, before) = totals
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                // As high with a + as without one.
                modifier = Modifier.heightIn(min = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(last?.first?.icon ?: R.drawable.ic_bottle, FeedTint)
                Text("Last feed", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                onAdd?.let { AddTo("a feed", FeedTint, it) }
            }
            if (last == null) Text("None yet", fontSize = bigSize, fontWeight = FontWeight.ExtraBold)
            last?.let { WhenAndHowMuch(it, ago, now) }
            HorizontalDivider(color = Line)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Total("${plural(summary.feeds.toLong(), "feed")} today", before.feeds?.let { byThisTimeText(it) })
                val bottles = before.bottleMillilitres?.let { byThisTimeText(it, "ml") }
                Total("${summary.bottleMillilitres} ml in bottles", bottles)
            }
        }
    }
}

/** The two large words side by side, or one under the other when they do not both fit at their full size. */
@Composable
private fun WhenAndHowMuch(
    last: LastFeed,
    since: String?,
    now: LocalDateTime,
) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.copy(fontSize = bigSize, fontWeight = FontWeight.ExtraBold)
    val ago = whenText(last, since)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fits =
            with(LocalDensity.current) {
                val amount =
                    last.amount?.let {
                        measurer
                            .measure(it, style)
                            .size.width
                            .toDp()
                    } ?: kindRoom.toDp()
                measurer
                    .measure(ago, style)
                    .size.width
                    .toDp() + besides + amount <= maxWidth
            }
        if (fits) {
            // Without an amount the small words on both sides share a line.
            val line = if (last.amount == null) Alignment.Bottom else Alignment.Top
            Row(horizontalArrangement = Arrangement.spacedBy(besides), verticalAlignment = line) {
                WhenFed(ago, feedTimeText(last.at, now))
                HowMuch(last, Modifier.weight(1f), Alignment.End)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WhenFed(ago, feedTimeText(last.at, now))
                HowMuch(last)
            }
        }
    }
}

/** "2 h 15 min ago" with a small "ago", or the date of an older feed. */
private fun whenText(
    last: LastFeed,
    ago: String?,
): AnnotatedString =
    buildAnnotatedString {
        append(ago ?: dateText(last.at.toLocalDate()))
        if (ago != null) {
            withStyle(SpanStyle(fontSize = 0.55.em, fontWeight = FontWeight.SemiBold)) { append(" ago") }
        }
    }

@Composable
private fun WhenFed(
    ago: AnnotatedString,
    time: String,
) {
    Column {
        Text(ago, fontWeight = FontWeight.ExtraBold, maxLines = 1, autoSize = fitOnOneLine(bigSize))
        Text(time, fontSize = 14.sp, color = Muted)
    }
}

@Composable
private fun HowMuch(
    last: LastFeed,
    modifier: Modifier = Modifier,
    align: Alignment.Horizontal = Alignment.Start,
) {
    Column(modifier, horizontalAlignment = align) {
        last.amount?.let {
            Text(it, fontWeight = FontWeight.ExtraBold, maxLines = 1, autoSize = fitOnOneLine(bigSize))
        }
        Text(
            last.kind,
            fontSize = 14.sp,
            color = Muted,
            textAlign = if (align == Alignment.End) TextAlign.End else TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RowScope.Total(
    text: String,
    before: String?,
) {
    Column(Modifier.weight(1f)) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        before?.let { Text(it, fontSize = 13.sp, color = Muted, lineHeight = 18.sp) }
    }
}

/**
 * What a [StatCard] says under its count, its count yesterday [before], and
 * what its + adds; without [onAdd] it has none.
 */
private class StatDetail(
    val text: String,
    val adds: String,
    val onAdd: (() -> Unit)?,
    val before: String? = null,
)

@Composable
private fun RowScope.StatCard(
    label: String,
    @DrawableRes icon: Int,
    tint: Tint,
    count: Int,
    detail: StatDetail,
) {
    Card(modifier = Modifier.weight(1f).fillMaxHeight()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon, tint, size = 32.dp)
                Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1, autoSize = fitOnOneLine(14.sp))
            }
            Row(modifier = Modifier.heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    count.toString(),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                detail.onAdd?.let { AddTo(detail.adds, tint, it) }
            }
            val text = listOfNotNull(detail.text, detail.before).joinToString("\n")
            Text(text, fontSize = 13.sp, color = Muted, lineHeight = 18.sp, minLines = 2)
        }
    }
}

/** Today's memory by its [title], or that there is none. */
@Composable
private fun MemoriesRow(
    title: String?,
    onAdd: (() -> Unit)?,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp).heightIn(min = 44.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(R.drawable.ic_star, MemoryTint, size = 32.dp)
            Column(Modifier.weight(1f)) {
                Text("Memories", fontWeight = FontWeight.SemiBold, maxLines = 1, autoSize = fitOnOneLine(14.sp))
                Text(
                    title ?: "None today",
                    fontSize = 13.sp,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            onAdd?.let { AddTo("a memory", MemoryTint, it) }
        }
    }
}

/** A card's own +, read out as "Add" and [what] it adds. */
@Composable
private fun AddTo(
    what: String,
    tint: Tint,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp).background(tint.background, RoundedCornerShape(14.dp)),
    ) {
        Icon(
            painterResource(R.drawable.ic_plus),
            contentDescription = "Add $what",
            tint = tint.foreground,
            modifier = Modifier.size(22.dp),
        )
    }
}
