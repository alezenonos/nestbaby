package com.alezenonos.nestbaby.reminders

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** A small store of text values by key; a null value removes the key. */
interface KeyValues {
    /** The value under [key], or null if there is none. */
    fun get(key: String): String?

    /** Keeps [value] under [key], or removes [key] if [value] is null. */
    fun put(
        key: String,
        value: String?,
    )

    /** Removes every key. */
    fun clear()
}

/** [KeyValues] over the phone's private preferences, which are not backed up (backups are off). */
class PreferenceKeyValues(
    private val prefs: SharedPreferences,
) : KeyValues {
    override fun get(key: String): String? = prefs.getString(key, null)

    override fun put(
        key: String,
        value: String?,
    ) = prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()

    override fun clear() = prefs.edit().clear().apply()
}

/**
 * This phone's reminder settings, the gaps it has already reminded about, and the next reminder it has
 * set an alarm for. None of it is synced.
 */
class ReminderPrefs(
    private val store: KeyValues,
) {
    private val state = MutableStateFlow(load())

    /** The current settings; everything is off until the parent switches something on. */
    val settings: StateFlow<ReminderSettings> = state.asStateFlow()

    /** Keeps [settings] and tells [settings]' watchers. */
    fun save(settings: ReminderSettings) {
        store.put(FEED, settings.feedAfter?.toMinutes()?.toString())
        store.put(NAPPY, settings.nappyAfter?.toMinutes()?.toString())
        store.put(FORGOT, settings.forgotAfter?.toMinutes()?.toString())
        store.put(QUIET_FROM, settings.quiet?.from?.toString())
        store.put(QUIET_TO, settings.quiet?.to?.toString())
        state.value = settings
    }

    /** The latest gap of each kind already reminded about, as (kind, the entry it counted from). */
    fun shown(): Set<Pair<ReminderKind, LocalDateTime>> =
        ReminderKind.entries
            .mapNotNull { kind -> store.get(SHOWN + kind.name)?.let { kind to LocalDateTime.parse(it) } }
            .toSet()

    /** Records that [reminder] was shown, replacing the earlier gap of its kind. */
    fun markShown(reminder: Reminder) = store.put(SHOWN + reminder.kind.name, reminder.since.toString())

    /** The reminder an alarm is set for, or null if none is. */
    fun next(): Reminder? {
        val kind = store.get(NEXT_KIND)
        val since = store.get(NEXT_SINCE)
        val at = store.get(NEXT_AT)
        return if (kind == null || since == null || at == null) {
            null
        } else {
            Reminder(ReminderKind.valueOf(kind), LocalDateTime.parse(since), LocalDateTime.parse(at))
        }
    }

    /** Keeps [reminder] as the one an alarm is set for; null forgets it. */
    fun saveNext(reminder: Reminder?) {
        store.put(NEXT_KIND, reminder?.kind?.name)
        store.put(NEXT_SINCE, reminder?.since?.toString())
        store.put(NEXT_AT, reminder?.at?.toString())
    }

    /** Forgets everything, as when the parent signs out. */
    fun clear() {
        store.clear()
        state.value = ReminderSettings()
    }

    private fun load(): ReminderSettings {
        fun minutes(key: String) = store.get(key)?.let { Duration.ofMinutes(it.toLong()) }
        val from = store.get(QUIET_FROM)
        val to = store.get(QUIET_TO)
        return ReminderSettings(
            feedAfter = minutes(FEED),
            nappyAfter = minutes(NAPPY),
            forgotAfter = minutes(FORGOT),
            quiet = if (from != null && to != null) QuietHours(LocalTime.parse(from), LocalTime.parse(to)) else null,
        )
    }

    private companion object {
        const val FEED = "feed_after_minutes"
        const val NAPPY = "nappy_after_minutes"
        const val FORGOT = "forgot_after_minutes"
        const val QUIET_FROM = "quiet_from"
        const val QUIET_TO = "quiet_to"
        const val SHOWN = "shown_"
        const val NEXT_KIND = "next_kind"
        const val NEXT_SINCE = "next_since"
        const val NEXT_AT = "next_at"
    }
}
