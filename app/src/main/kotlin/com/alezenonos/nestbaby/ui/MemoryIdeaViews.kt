package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.NAPPY_SIZES
import com.alezenonos.nestbaby.logbook.NEW_NAPPY_SIZE
import com.alezenonos.nestbaby.logbook.nappySizeTitle
import com.alezenonos.nestbaby.ui.theme.MemoryTint

/**
 * Ideas for a memory's title under its empty box: one of the [sets] at a time, the next after "More ideas". A
 * tap gives the title to [onPick]; a new nappy size asks which one first. With [startAsking] it opens on that.
 */
@Composable
internal fun MemoryIdeas(
    sets: List<List<String>>,
    startAsking: Boolean = false,
    onPick: (String) -> Unit,
) {
    var place by rememberSaveable { mutableIntStateOf(0) }
    var asking by rememberSaveable { mutableStateOf(startAsking) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionLabel(if (asking) "Which size?" else "Need an idea?")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (asking) {
                NAPPY_SIZES.forEach { size ->
                    val spoken = Modifier.semantics { contentDescription = "Size $size" }
                    Idea("$size", spoken) { onPick(nappySizeTitle(size)) }
                }
                Other("Other ideas") { asking = false }
            } else {
                sets[place % sets.size].forEach { idea ->
                    Idea(idea) { if (idea == NEW_NAPPY_SIZE) asking = true else onPick(idea) }
                }
                Other("More ideas") { place += 1 }
            }
        }
    }
}

@Composable
private fun Idea(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) = FilterChip(
    selected = false,
    onClick = onClick,
    label = { Text(text, fontSize = 15.sp) },
    modifier = modifier,
    colors =
        FilterChipDefaults.filterChipColors(
            containerColor = MemoryTint.background,
            labelColor = MemoryTint.foreground,
        ),
)

/** The chip that shows other ideas. */
@Composable
private fun Other(
    text: String,
    onClick: () -> Unit,
) = FilterChip(selected = false, onClick = onClick, label = { Text(text, fontSize = 15.sp) })
