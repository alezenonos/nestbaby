package com.alezenonos.nestbaby.reminders

/**
 * How this phone's reminders ring, with the line the Reminders screen shows so the parent knows which is
 * in effect. Exact alarms need the "Alarms & reminders" permission; without it Android may hold an alarm
 * back while the phone is idle, with no promised limit, and ring it with others later.
 */
enum class AlarmTiming(
    val note: String,
) {
    EXACT("Reminders ring on time."),
    APPROXIMATE(
        "While the phone is idle, a reminder may ring late. Allow \"Alarms & reminders\" for NestBaby to " +
            "ring them on time.",
    ),
}

/** [AlarmTiming.EXACT] when the phone lets this app set exact alarms, else [AlarmTiming.APPROXIMATE]. */
fun alarmTiming(exactAllowed: Boolean): AlarmTiming = if (exactAllowed) AlarmTiming.EXACT else AlarmTiming.APPROXIMATE
