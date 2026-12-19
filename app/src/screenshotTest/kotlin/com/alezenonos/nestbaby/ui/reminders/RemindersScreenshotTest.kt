package com.alezenonos.nestbaby.ui.reminders

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.reminders.ReminderSettings
import com.alezenonos.nestbaby.reminders.ReminderSwitch
import com.alezenonos.nestbaby.reminders.turn
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun RemindersOffScreenshot() = NestBabyTheme { RemindersScreen(ReminderSettings(), null, {}, {}) { _, _ -> } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun RemindersOnScreenshot() =
    NestBabyTheme {
        val on = ReminderSwitch.entries.fold(ReminderSettings()) { settings, switch -> settings.turn(switch, on = true) }
        RemindersScreen(on, null, {}, {}) { _, _ -> }
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun RemindersRefusedScreenshot() =
    NestBabyTheme { RemindersScreen(ReminderSettings(), NOTIFICATIONS_REFUSED, {}, {}) { _, _ -> } }
