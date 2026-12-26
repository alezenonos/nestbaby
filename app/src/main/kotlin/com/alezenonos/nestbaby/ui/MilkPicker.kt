package com.alezenonos.nestbaby.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.feeding.BottleMilk
import com.alezenonos.nestbaby.feeding.addableMilk
import com.alezenonos.nestbaby.feeding.milkChoices

/** Which milk a bottle held: [MilkSearch] over the family's [used] milks and all the others. A tap picks one. */
@Composable
internal fun MilkPicker(
    used: List<BottleMilk>,
    onBack: () -> Unit,
    onPick: (BottleMilk) -> Unit,
) {
    BackHandler(onBack = onBack)
    var typed by rememberSaveable { mutableStateOf("") }
    MilkSearch(typed, used, onBack, onType = { typed = it }, onPick = onPick)
}

/**
 * One list of whole milk names, the [used] ones first, and the search over it, which stays in place while the
 * list changes to what matches [typed]. A name that is not there can be added.
 */
@Composable
internal fun MilkSearch(
    typed: String,
    used: List<BottleMilk>,
    onBack: () -> Unit,
    onType: (String) -> Unit,
    onPick: (BottleMilk) -> Unit,
) {
    val found = remember(typed, used) { milkChoices(typed, used) }
    val addable = remember(typed, used) { addableMilk(typed, used) }
    val scroll = rememberLazyListState()
    LaunchedEffect(typed) { scroll.scrollToItem(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle("Which milk?", onBack)
        OutlinedTextField(
            value = typed,
            onValueChange = onType,
            label = { Text("Search or type a milk") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )
        LazyColumn(
            state = scroll,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (typed.isBlank()) {
                milks("Your milks", found.filter { it in used }, onPick)
                milks("All milks", found.filterNot { it in used }, onPick)
            } else {
                milks("In the list", found, onPick)
            }
            addable?.let { milk ->
                item { AddNew("Add “${milk.name}” as a new milk") { onPick(milk) } }
            }
        }
    }
}

private fun LazyListScope.milks(
    title: String,
    milks: List<BottleMilk>,
    onPick: (BottleMilk) -> Unit,
) {
    if (milks.isEmpty()) return
    item { SectionLabel(title) }
    items(milks) { milk ->
        Card(modifier = Modifier.fillMaxWidth().clickable { onPick(milk) }) {
            Text(
                milk.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
    }
}

/** The button under a search that adds what was typed when it is not in the list. */
@Composable
internal fun AddNew(
    label: String,
    onAdd: () -> Unit,
) {
    FilledTonalButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 6.dp))
    }
}

/** The back arrow and [title] at the top of a full screen. */
@Composable
internal fun ScreenTitle(
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.height(64.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
    }
}
