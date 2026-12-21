package com.alezenonos.nestbaby.ui.reminders

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.gapText
import com.alezenonos.nestbaby.reminders.AlarmTiming
import com.alezenonos.nestbaby.reminders.ReminderScheduler
import com.alezenonos.nestbaby.reminders.ReminderSettings
import com.alezenonos.nestbaby.reminders.ReminderSwitch
import com.alezenonos.nestbaby.reminders.alarmTimingOf
import com.alezenonos.nestbaby.reminders.isOn
import com.alezenonos.nestbaby.reminders.notificationsAllowed
import com.alezenonos.nestbaby.reminders.stepInterval
import com.alezenonos.nestbaby.reminders.stepTime
import com.alezenonos.nestbaby.reminders.turn
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.Duration

/** Shown when the parent does not allow notifications, after the switch goes back off. */
internal const val NOTIFICATIONS_REFUSED =
    "Notifications are off for this app, so a reminder can't ring. Allow them in the phone's settings to switch one on."

/**
 * The Reminders screen over this phone's [scheduler]: switching a reminder on asks for the notification
 * permission first, and a refusal leaves the switch off with [NOTIFICATIONS_REFUSED]. The screen says
 * whether reminders ring on time, and offers the phone's "Alarms & reminders" page when they don't.
 */
@Composable
internal fun RemindersHost(
    scheduler: ReminderScheduler,
    onBack: () -> Unit,
) {
    val settings by scheduler.settings.collectAsState()
    val context = LocalContext.current
    var note by rememberSaveable { mutableStateOf<String?>(null) }
    var waiting by rememberSaveable { mutableStateOf<ReminderSwitch?>(null) }
    var timing by remember { mutableStateOf(alarmTimingOf(context)) }
    // Back from the phone's page: read the timing again, and set the alarm again in the timing now in effect.
    val alarmsPage =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            timing = alarmTimingOf(context)
            scheduler.arm()
        }
    val allowExact = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val uri = Uri.fromParts("package", context.packageName, null)
            alarmsPage.launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri))
        }
    }
    // Back from the phone's notification page: the refusal note goes once notifications are allowed.
    val notificationsPage =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (notificationsAllowed(context)) note = null
        }
    val openNotificationSettings = {
        notificationsPage.launch(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val switch = waiting
            waiting = null
            if (!granted) {
                note = NOTIFICATIONS_REFUSED
            } else if (switch != null) {
                scheduler.save(scheduler.settings.value.turn(switch, on = true))
            }
        }
    val notes = Notes(note, timing, allowExact, openNotificationSettings)
    RemindersScreen(settings, notes, onBack, onChange = scheduler::save) { switch, on ->
        note = null
        val needsAsking = on && switch.notifies && !notificationsAllowed(context)
        if (needsAsking) {
            waiting = switch
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            scheduler.save(settings.turn(switch, on))
        }
    }
}

/**
 * What the Reminders screen tells the parent: [note], a line about the last switch that could not go on,
 * and [timing], whether reminders ring on time; when they may not, [onAllowExact] opens the phone's page to
 * allow it. After a refusal, [onOpenNotificationSettings] opens the phone's notification page for this app,
 * since Android stops asking once notifications are refused.
 */
internal class Notes(
    val note: String? = null,
    val timing: AlarmTiming = AlarmTiming.EXACT,
    val onAllowExact: () -> Unit = {},
    val onOpenNotificationSettings: () -> Unit = {},
)

/** Three reminders and quiet hours, each with a switch and, while on, its interval or times, and [notes]. */
@Composable
internal fun RemindersScreen(
    settings: ReminderSettings,
    notes: Notes,
    onBack: () -> Unit,
    onChange: (ReminderSettings) -> Unit,
    onTurn: (ReminderSwitch, Boolean) -> Unit,
) {
    FormScreen(
        title = "Reminders",
        onBack = onBack,
        bottom = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(notes.timing.note, color = Muted, fontSize = 13.sp)
                if (notes.timing == AlarmTiming.APPROXIMATE) {
                    TextButton(onClick = notes.onAllowExact) { Text("Allow on-time reminders") }
                }
            }
        },
    ) {
        Text("These ring on this phone only. The other parent chooses their own.", color = Muted, fontSize = 14.sp)
        notes.note?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
        if (notes.note == NOTIFICATIONS_REFUSED) {
            TextButton(onClick = notes.onOpenNotificationSettings) { Text("Open notification settings") }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                val feed = ReminderRow("Feed reminder", "When no feed is logged for", ReminderSwitch.FEED)
                Interval(feed, settings.feedAfter, onTurn) { onChange(settings.copy(feedAfter = it)) }
                val nappy = ReminderRow("Nappy reminder", "When no nappy is logged for", ReminderSwitch.NAPPY)
                Interval(nappy, settings.nappyAfter, onTurn) { onChange(settings.copy(nappyAfter = it)) }
                val forgot = ReminderRow("Forgot to log?", "Ask after nothing is logged for", ReminderSwitch.FORGOT)
                Interval(forgot, settings.forgotAfter, onTurn) { onChange(settings.copy(forgotAfter = it)) }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                SwitchRow("Quiet hours", "Reminders wait until they end", settings.isOn(ReminderSwitch.QUIET)) {
                    onTurn(ReminderSwitch.QUIET, it)
                }
                settings.quiet?.let { quiet ->
                    StepRow("From", quiet.from.toString()) { up ->
                        onChange(settings.copy(quiet = quiet.copy(from = stepTime(quiet.from, up))))
                    }
                    StepRow("To", quiet.to.toString()) { up ->
                        onChange(settings.copy(quiet = quiet.copy(to = stepTime(quiet.to, up))))
                    }
                }
            }
        }
    }
}

/** A reminder's row on the screen: its [title], what its interval means ([detail]) and its [switch]. */
private class ReminderRow(
    val title: String,
    val detail: String,
    val switch: ReminderSwitch,
)

/** A reminder's switch and, while it is on, its interval. */
@Composable
private fun Interval(
    row: ReminderRow,
    after: Duration?,
    onTurn: (ReminderSwitch, Boolean) -> Unit,
    onAfter: (Duration) -> Unit,
) {
    SwitchRow(row.title, row.detail, after != null) { onTurn(row.switch, it) }
    after?.let { StepRow("After", gapText(it.toMinutes())) { up -> onAfter(stepInterval(it, up)) } }
}

@Composable
private fun SwitchRow(
    title: String,
    detail: String,
    on: Boolean,
    onTurn: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, fontSize = 13.sp, color = Muted)
        }
        Switch(checked = on, onCheckedChange = onTurn)
    }
}

/** A value between − and + buttons, half an hour a step. */
@Composable
private fun StepRow(
    label: String,
    value: String,
    onStep: (up: Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, fontSize = 14.sp, color = Muted, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { onStep(false) }, modifier = Modifier.size(40.dp)) {
            Text("−", fontSize = 20.sp)
        }
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        FilledTonalIconButton(onClick = { onStep(true) }, modifier = Modifier.size(40.dp)) {
            Text("+", fontSize = 20.sp)
        }
    }
}
