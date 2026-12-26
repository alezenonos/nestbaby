package com.alezenonos.nestbaby.ui.night

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleStartEffect
import com.alezenonos.nestbaby.night.NightStage
import com.alezenonos.nestbaby.night.NightVisit
import java.time.LocalDateTime

/** Opens the night screen each time the app comes to the front at night, until it is closed. */
internal class NightDoor(
    visit: NightVisit,
    private var left: Boolean = false,
) {
    var visit by mutableStateOf(visit)
        private set

    /** The app went to the back. */
    fun leave() {
        left = true
    }

    /** The app is at the front. It was not away if the phone was only turned, or if a tapped reminder brought it. */
    fun enter(now: LocalDateTime) {
        if (left) visit = visit.back(now)
        left = false
    }

    fun close() {
        visit = visit.copy(closed = true)
        left = false
    }

    fun go(
        stage: NightStage,
        now: LocalDateTime,
    ) {
        visit = visit.go(stage, now)
    }

    companion object {
        val saver =
            Saver<NightDoor, Pair<NightVisit, Boolean>>(
                save = { it.visit to it.left },
                restore = { NightDoor(it.first, it.second) },
            )
    }
}

@Composable
internal fun rememberNightDoor(): NightDoor {
    val door = rememberSaveable(saver = NightDoor.saver) { NightDoor(NightVisit(LocalDateTime.now())) }
    val activity = LocalActivity.current
    LifecycleStartEffect(door) {
        door.enter(LocalDateTime.now())
        onStopOrDispose { if (activity?.isChangingConfigurations != true) door.leave() }
    }
    return door
}
