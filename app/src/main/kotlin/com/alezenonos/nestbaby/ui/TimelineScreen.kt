package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.emptyTimelineText
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate

private val filters =
    listOf(
        null to "All",
        Category.FEED to "Feeds",
        Category.NAPPY to "Nappies",
        Category.HEALTH to "Health",
    )

/**
 * The nappy photos on the Timeline: the [entries] that have one get a mark, [onList] opens the list for the doctor,
 * and [question] asks about old ones.
 */
internal class TimelinePhotos(
    val entries: Set<String>,
    val onList: () -> Unit,
    val question: (@Composable () -> Unit)? = null,
)

/** Every entry, newest first, grouped by day, with a filter per category, and [photos] for a parent. */
@Composable
internal fun TimelineScreen(
    book: Logbook,
    today: LocalDate,
    photos: TimelinePhotos? = null,
    onOpen: (Entry) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf<Category?>(null) }
    Column {
        Row(modifier = Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filters.forEach { (category, label) ->
                FilterChip(selected = filter == category, onClick = { filter = category }, label = { Text(label) })
            }
        }
        // Kept while nothing changes: brought-in history is thousands of entries, and the clock redraws each second.
        val days = remember(book, filter) { book.only(filter).byDay() }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            photos?.question?.let { item(key = "old photos") { it() } }
            if (filter == Category.NAPPY && photos != null && photos.entries.isNotEmpty()) {
                item(key = "photos") { NappyPhotosRow(photos.onList) }
            }
            if (days.isEmpty()) {
                item(key = "empty") {
                    Text(emptyTimelineText(filter), color = Muted, modifier = Modifier.padding(top = 24.dp))
                }
            }
            days.forEach { day ->
                item(key = day.date.toString()) {
                    val name =
                        when (day.date) {
                            today -> "Today"
                            today.minusDays(1) -> "Yesterday"
                            else ->
                                day.date.dayOfWeek.name
                                    .lowercase()
                                    .replaceFirstChar { it.uppercase() }
                        }
                    Column(modifier = Modifier.padding(top = 8.dp)) { SectionLabel("$name · ${dateText(day.date)}") }
                }
                items(day.entries, key = { it.id }) { entry ->
                    EntryRow(entry, hasPhoto = photos?.entries?.contains(entry.id) == true) { onOpen(entry) }
                }
            }
        }
    }
}
