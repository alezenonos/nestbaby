package com.alezenonos.nestbaby

import android.app.UiModeManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import com.alezenonos.nestbaby.look.ScreenChoice
import com.alezenonos.nestbaby.look.ScreenPrefs
import com.alezenonos.nestbaby.reminders.ReminderTap
import com.alezenonos.nestbaby.ui.AppRoot
import com.alezenonos.nestbaby.ui.NestBabyApp
import com.alezenonos.nestbaby.ui.look.ScreenHost
import com.alezenonos.nestbaby.ui.theme.DarkPalette
import com.alezenonos.nestbaby.ui.theme.LightPalette
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import java.time.LocalTime

private const val TICK_MILLIS = 1_000L

// What the phone puts behind its three buttons, the same as edge to edge has by itself.
private val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

/**
 * The app's single activity. With backend settings it opens on the parent's account; without
 * them it hosts the draft app over sample data.
 */
class MainActivity : ComponentActivity() {
    /** Reminders tapped on this phone, each delivered once to the screens. */
    private val taps = Channel<ReminderTap>(Channel.CONFLATED)
    private val tapFlow = taps.receiveAsFlow()

    private var time by mutableStateOf(LocalTime.now())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NestBabyApplication
        val backend = app.backend
        val flows = app.flows
        // Read once: after a rotation the screens keep their own state, and the form must not open again.
        if (savedInstanceState == null) tapped(intent)
        setContent {
            NestBabyTheme(dark = darkNow(app.screen)) {
                ScreenHost(app.screen) {
                    if (backend != null && flows != null) {
                        AppRoot(backend, flows, tapFlow, app.reports, app.google)
                    } else {
                        NestBabyApp()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Before the first frame: the night may have begun while the app was away.
        time = LocalTime.now()
        (application as NestBabyApplication).cameToFront()
    }

    /**
     * Whether the screens are dark now, by [prefs]. Keeps in step with it the phone's own bars, what is behind
     * the screens, and what the phone shows while the app starts.
     */
    @Composable
    private fun darkNow(prefs: ScreenPrefs): Boolean {
        val settings by prefs.settings.collectAsState()
        val phoneIsDark = isSystemInDarkTheme()
        val dark by remember(phoneIsDark) { derivedStateOf { settings.isDark(phoneIsDark, time) } }
        LaunchedEffect(settings.choice) {
            while (settings.choice == ScreenChoice.NIGHT) {
                delay(TICK_MILLIS)
                time = LocalTime.now()
            }
        }
        LaunchedEffect(dark) {
            enableEdgeToEdge(
                SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
            )
            window.setBackgroundDrawable((if (dark) DarkPalette else LightPalette).paper.toArgb().toDrawable())
        }
        LaunchedEffect(settings.opensDark) { startIn(settings.opensDark) }
        return dark
    }

    /** Has the phone show a [dark] or light screen while the app starts, or its own; its own before Android 12. */
    private fun startIn(dark: Boolean?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (dark) {
                // For one app, this hands the choice back to the phone.
                null -> UiModeManager.MODE_NIGHT_AUTO
                true -> UiModeManager.MODE_NIGHT_YES
                false -> UiModeManager.MODE_NIGHT_NO
            },
        )
    }

    /** A reminder tapped while the app is open: its form opens over the screens as they are. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        tapped(intent)
    }

    private fun tapped(intent: Intent) {
        ReminderTap.named(intent.getStringExtra(ReminderTap.EXTRA))?.let(taps::trySend)
    }
}
