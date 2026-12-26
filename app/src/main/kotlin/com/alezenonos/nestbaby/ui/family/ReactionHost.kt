package com.alezenonos.nestbaby.ui.family

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.feeding.ReactionWatch
import com.alezenonos.nestbaby.logbook.EntryStore
import com.alezenonos.nestbaby.logbook.HEALTH_NAME_LIMIT
import com.alezenonos.nestbaby.logbook.HealthItem
import com.alezenonos.nestbaby.logbook.HealthKind
import com.alezenonos.nestbaby.logbook.HealthProfile
import com.alezenonos.nestbaby.logbook.allergies
import com.alezenonos.nestbaby.logbook.allergiesShared
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.Logging

/** The app over [logging], asking a parent of the family in [view]. Guests do not keep the allergies. */
@Composable
internal fun AskingAboutReactions(
    logging: Logging,
    view: FamilyView?,
    app: @Composable (Logging) -> Unit,
) {
    val baby = logging.parents?.baby
    val profile = if (view?.isGuest == false) baby?.health else null
    AskingAboutReactions(logging.store, profile) { app(remember(logging, it) { logging.over(it) }) }
}

private fun HealthProfile.allergyNames(): List<String> {
    val allergies = items.value.allergies()
    return allergies.map { it.name }
}

/**
 * The app over [store], with a question about each food a parent notes a reaction to. Without a [profile], as for a
 * guest, nobody is asked.
 */
@Composable
internal fun AskingAboutReactions(
    store: EntryStore,
    profile: HealthProfile?,
    app: @Composable (EntryStore) -> Unit,
) {
    var noticed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val watched =
        remember(store, profile) {
            if (profile == null) return@remember store
            ReactionWatch(store, profile::allergyNames) { noticed = noticed + it }
        }
    app(watched)
    val food = noticed.firstOrNull() ?: return
    if (profile != null) key(food) { ReactionHost(food, profile) { noticed = noticed.drop(1) } }
}

/**
 * Asks a parent who noted a reaction to [food] whether to put it on the baby's allergies, and opens the usual form
 * with the food filled in. Nothing is added until they save it. [onDone] runs after either answer.
 */
@Composable
private fun ReactionHost(
    food: String,
    profile: HealthProfile,
    onDone: () -> Unit,
) {
    val items by profile.items.collectAsState()
    var writing by rememberSaveable { mutableStateOf(false) }
    if (!writing) {
        ReactionQuestion(food, onOpen = { writing = true }, onDone)
        return
    }
    BackHandler(onBack = onDone)
    val allergy = HealthItem(HealthKind.ALLERGY, food.take(HEALTH_NAME_LIMIT), shared = items.allergiesShared())
    FullScreen {
        HealthItemScreen(allergy, onBack = onDone, onDelete = null) {
            profile.add(it)
            onDone()
        }
    }
}

/** The question itself. It only repeats what the parent noted: the app does not say what a reaction means. */
@Composable
internal fun ReactionQuestion(
    food: String,
    onOpen: () -> Unit,
    onNotNow: () -> Unit,
) = AlertDialog(
    onDismissRequest = onNotNow,
    title = { Text("Add $food to the allergies?", fontSize = 20.sp) },
    text = { Text("You noted a reaction to $food. Nothing is added until you save the form.", fontSize = 16.sp) },
    confirmButton = { TextButton(onClick = onOpen) { Text("Open the allergy form") } },
    dismissButton = { TextButton(onClick = onNotNow) { Text("Not now") } },
)
