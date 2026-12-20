package com.alezenonos.nestbaby.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.AlarmManagerCompat
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.alezenonos.nestbaby.MainActivity
import com.alezenonos.nestbaby.NestBabyApplication
import com.alezenonos.nestbaby.R
import java.time.LocalDateTime
import java.time.ZoneId

/** Which form a tapped reminder opens: the feed choices or the nappy form. */
enum class ReminderTap {
    FEED,
    NAPPY,
    ;

    companion object {
        /** The intent extra that carries a tap's name to [MainActivity]. */
        const val EXTRA = "open_form"

        /** What a reminder of [kind] opens. */
        fun of(kind: ReminderKind): ReminderTap =
            when (kind) {
                ReminderKind.FEED, ReminderKind.FORGOT_FEED -> FEED
                ReminderKind.NAPPY, ReminderKind.FORGOT_NAPPY -> NAPPY
            }

        /** The tap named by an intent extra, or null for none or an unknown name. */
        fun named(name: String?): ReminderTap? = entries.firstOrNull { it.name == name }
    }
}

/**
 * [Alarms] over the phone's alarm service. With the "Alarms & reminders" permission the alarm is exact;
 * without it, inexact, so Android may ring it late while the phone is idle ([AlarmTiming]). Either way it
 * rings while the phone dozes.
 */
class AndroidAlarms(
    private val context: Context,
) : Alarms {
    private val manager get() = context.getSystemService(AlarmManager::class.java)

    override fun set(at: LocalDateTime) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (alarmTimingOf(context) == AlarmTiming.EXACT) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent())
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent())
        }
    }

    override fun cancel() = manager.cancel(intent())

    private fun intent(): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

/** How reminders ring on this phone now: exact once the parent allows "Alarms & reminders". */
fun alarmTimingOf(context: Context): AlarmTiming =
    alarmTiming(AlarmManagerCompat.canScheduleExactAlarms(context.getSystemService(AlarmManager::class.java)))

/** Whether the parent allows this app's notifications; before Android 13 no permission is needed. */
fun notificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

/** Posts reminders as notifications on the "Reminders" channel; one notification per kind of tap. */
class ReminderNotifier(
    private val context: Context,
) {
    /** Shows [shown], unless the parent has not allowed notifications. */
    fun show(shown: Shown) {
        // Checked here, not through notificationsAllowed, so the check sits beside the call that needs it.
        val refused =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        if (refused) return
        val tap = ReminderTap.of(shown.reminder.kind)
        val open =
            Intent(context, MainActivity::class.java)
                .putExtra(ReminderTap.EXTRA, tap.name)
                .addFlags(OPEN_FLAGS)
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(shown.text.title)
                .setContentText(shown.text.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(shown.text.text))
                .setContentIntent(
                    PendingIntent.getActivity(
                        context,
                        tap.ordinal,
                        open,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                ).setAutoCancel(true)
                .build()
        NotificationManagerCompat.from(context).run {
            createNotificationChannel(
                NotificationChannelCompat
                    .Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName("Reminders")
                    .build(),
            )
            notify(tap.ordinal + 1, notification)
        }
    }

    private companion object {
        const val CHANNEL = "reminders"

        // Single top: an open app gets the tap in onNewIntent and keeps what it was doing, a timed feed too.
        const val OPEN_FLAGS =
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
}

/** Shows the reminder whose alarm just rang, and sets the alarm for the next. */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        // With notifications refused the reminder stays pending, to ring once they are allowed and the app opens.
        if (!notificationsAllowed(context)) return
        val app = context.applicationContext as NestBabyApplication
        app.reminders.fired()?.let(ReminderNotifier(context)::show)
    }
}

/**
 * Sets the alarm again after the phone restarts, the app is updated, the clock or time zone changes, or the
 * parent allows exact alarms (so the next reminder rings on time).
 */
class ReminderRestartReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action !in RESTARTS) return
        (context.applicationContext as NestBabyApplication).reminders.arm()
    }

    private companion object {
        val RESTARTS =
            setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                // An update or a force stop removes the app's alarms.
                Intent.ACTION_MY_PACKAGE_REPLACED,
                // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED, spelled out: the constant is
                // Android 12's, and the broadcast only comes on Android 12 and later anyway.
                "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
            )
    }
}
