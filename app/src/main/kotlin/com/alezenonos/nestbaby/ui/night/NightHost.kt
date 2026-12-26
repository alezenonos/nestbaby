package com.alezenonos.nestbaby.ui.night

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.night.Night
import com.alezenonos.nestbaby.night.NightPlan
import com.alezenonos.nestbaby.night.NightPlans
import com.alezenonos.nestbaby.night.NightSays
import com.alezenonos.nestbaby.night.NightStage
import com.alezenonos.nestbaby.night.NightTap
import com.alezenonos.nestbaby.night.firstTurnEnds
import com.alezenonos.nestbaby.night.lastFedText
import com.alezenonos.nestbaby.night.offDuty
import com.alezenonos.nestbaby.night.summary
import com.alezenonos.nestbaby.night.turnAt
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.NightLink
import com.alezenonos.nestbaby.ui.ParentTools
import com.alezenonos.nestbaby.ui.currentTime
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDateTime

/** The night screen over the tabs, for a parent of [view]'s family with a plan, while [door] is open. */
@Composable
internal fun NightHost(
    door: NightDoor,
    nights: NightPlans,
    view: FamilyView,
    books: StateFlow<Logbook>,
    clock: () -> LocalDateTime = LocalDateTime::now,
) {
    val plan by nights.plan.collectAsState()
    val book by books.collectAsState()
    val now = currentTime(clock, ticking = true)
    val me = view.userId
    val turn = plan?.turnAt(now, view.parentIds)
    // Off, the steps are the other parent's: this one's next turn begins from the first.
    LaunchedEffect(turn?.on) { if (turn != null && turn.on != me) door.go(NightStage.FIRST, now) }
    val current = plan
    if (current == null || turn == null || !door.visit.shows(now)) return
    val other = view.otherParent
    val says =
        if (turn.on == me) {
            Night(view.childName, current, turn.until, other?.let(view::nameOf), lastFedText(book, now))
                .says(door.visit.stage, now)
        } else {
            offDuty(view.nameOf(turn.on))
        }
    val onTap = { tap: NightTap ->
        when (tap) {
            is NightTap.Go -> door.go(tap.stage, now)
            NightTap.Swapped -> other?.let { nights.handTo(it, now) } ?: Unit
            NightTap.TakeOver -> nights.handTo(me, now)
        }
    }
    DarkNight(says, onTap, door::close)
}

/** [plan]'s night screen in daylight: the taps lead on as they do at night, and change nothing. */
@Composable
internal fun NightRehearsal(
    plan: NightPlan,
    view: FamilyView,
    onClose: () -> Unit,
) {
    var stage by rememberSaveable { mutableStateOf(NightStage.FIRST) }
    var off by rememberSaveable { mutableStateOf(false) }
    val now = currentTime(LocalDateTime::now, ticking = false)
    val other = view.otherParent?.let(view::nameOf)
    val night = Night(view.childName, plan, plan.firstTurnEnds(view.parentIds), other, lastFed = null)
    val onTap = { tap: NightTap ->
        off = tap == NightTap.Swapped
        stage = (tap as? NightTap.Go)?.stage ?: NightStage.FIRST
    }
    DarkNight(if (off && other != null) offDuty(other) else night.says(stage, now), onTap, onClose)
}

/** The night screen, dark whatever look the app has, and the phone's own bars with it. */
@Composable
private fun DarkNight(
    says: NightSays,
    onTap: (NightTap) -> Unit,
    onClose: () -> Unit,
) {
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val light = bars?.isAppearanceLightStatusBars == true
        bars?.isAppearanceLightStatusBars = false
        onDispose { bars?.isAppearanceLightStatusBars = light }
    }
    BackHandler(onBack = onClose)
    NestBabyTheme(dark = true) { FullScreen { NightScreen(says, onTap, onClose) } }
}

/** The Family tab's row about the night plan of [view]'s family. */
@Composable
internal fun nightLink(
    tools: ParentTools?,
    view: FamilyView,
    onOpen: () -> Unit,
): NightLink {
    val plan =
        tools?.nights?.let { nights ->
            val saved by nights.plan.collectAsState()
            saved
        }
    return plan?.let { NightLink(it.summary(view.parentIds, view::nameOf), onOpen) } ?: NightLink(onOpen = onOpen)
}
