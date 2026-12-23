package com.alezenonos.nestbaby

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.alezenonos.nestbaby.reminders.ReminderTap
import com.alezenonos.nestbaby.ui.AppRoot
import com.alezenonos.nestbaby.ui.NestBabyApp
import com.alezenonos.nestbaby.ui.reports.ReportsHost
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The app's single activity. With backend settings it opens on the parent's account; without
 * them it hosts the draft app over sample data.
 */
class MainActivity : ComponentActivity() {
    /** Reminders tapped on this phone, each delivered once to the screens. */
    private val taps = Channel<ReminderTap>(Channel.CONFLATED)
    private val tapFlow = taps.receiveAsFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NestBabyApplication
        val backend = app.backend
        val flows = app.flows
        // Read once: after a rotation the screens keep their own state, and the form must not open again.
        if (savedInstanceState == null) tapped(intent)
        setContent {
            NestBabyTheme {
                if (backend != null && flows != null) {
                    ReportsHost(app.reports) { AppRoot(backend, flows, tapFlow) }
                } else {
                    NestBabyApp()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as NestBabyApplication).cameToFront()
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
