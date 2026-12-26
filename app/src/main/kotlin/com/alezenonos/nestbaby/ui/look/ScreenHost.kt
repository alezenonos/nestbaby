package com.alezenonos.nestbaby.ui.look

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.alezenonos.nestbaby.look.ScreenPrefs
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.Setting

/** The app ([content]) with this phone's screen choice in [prefs], whose own screen opens over it. */
@Composable
internal fun ScreenHost(
    prefs: ScreenPrefs,
    content: @Composable () -> Unit,
) {
    val settings by prefs.settings.collectAsState()
    var open by rememberSaveable { mutableStateOf(false) }
    val access = ScreenAccess(settings.summary, { open = true }, { open = false })
    CompositionLocalProvider(LocalScreen provides access, content = content)
    if (open) {
        BackHandler { open = false }
        FullScreen { ScreenScreen(settings, onBack = { open = false }, onChange = prefs::save) }
    }
}

/** The Family tab's row for this phone's screen. */
@Composable
internal fun ScreenSetting() {
    LocalScreen.current?.let { Setting("Screen", it.summary, onClick = it.onOpen) }
}
