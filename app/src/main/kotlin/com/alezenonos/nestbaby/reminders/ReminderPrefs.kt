package com.alezenonos.nestbaby.reminders

import android.content.SharedPreferences
import androidx.core.content.edit
import com.alezenonos.nestbaby.night.OffTurns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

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
    ) {
        prefs.edit {
            if (value == null) remove(key) else putString(key, value)
        }
    }

    override fun clear() {
        prefs.edit { clear() }
    }
}

/**
 * This phone's reminder settings, the gaps it has already reminded about, the reminders still to show and
 * when it last synced. None of it is synced to the server.
 *
 * Times are kept as moments, like the entries, so after a time zone change a saved reminder still counts from
 * the same entry; the last sync is read on the clock of [zone].
 */
class ReminderPrefs(
    private val store: KeyValues,
    val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val state = MutableStateFlow(load())

    /** The current settings; everything is off until the parent switches something on. */
    val settings: StateFlow<ReminderSettings> = state.asStateFlow()

    /** Keeps [settings] and tells [settings]' watchers, for an alarm that rings while the app is closed too. */
    fun save(settings: ReminderSettings) {
        store.put(FEED, settings.feedAfter?.toMinutes()?.toString())
        store.put(NAPPY, settings.nappyAfter?.toMinutes()?.toString())
        store.put(FORGOT, settings.forgotAfter?.toMinutes()?.toString())
        store.put(QUIET_FROM, settings.quiet?.from?.toString())
        store.put(QUIET_TO, settings.quiet?.to?.toString())
        store.put(OFF, settings.off?.text())
        state.value = settings
    }

    /** The latest gap of each kind already reminded about, as (kind, the entry it counted from). */
    fun shown(): Set<Pair<ReminderKind, Instant>> =
        ReminderKind.entries
            .mapNotNull { kind -> store.get(SHOWN + kind.name)?.let { kind to moment(it, zone()) } }
            .toSet()

    /** Records that [reminder] was shown, replacing the earlier gap of its kind. */
    fun markShown(reminder: Reminder) = store.put(SHOWN + reminder.kind.name, reminder.since.toString())

    /** The reminders worked out from the latest entries and not shown yet, soonest first. */
    fun pending(): List<Reminder> =
        store
            .get(PENDING)
            ?.lines()
            ?.filter { it.isNotEmpty() }
            ?.map { line ->
                val (kind, since, at) = line.split(SEPARATOR)
                Reminder(ReminderKind.valueOf(kind), moment(since, zone()), moment(at, zone()))
            }.orEmpty()

    /** Keeps [reminders] as the pending ones, so an alarm can show them while the app is closed. */
    fun savePending(reminders: List<Reminder>) =
        store.put(
            PENDING,
            reminders
                .joinToString("\n") { listOf(it.kind.name, "${it.since}", "${it.at}").joinToString(SEPARATOR) }
                .ifEmpty { null },
        )

    /** When this phone last finished a sync, or null if it never has. */
    fun lastSynced(): LocalDateTime? = store.get(LAST_SYNCED)?.let(::read)

    /** Records when this phone last finished a sync. */
    fun saveLastSynced(at: LocalDateTime?) = store.put(LAST_SYNCED, at?.let(::write))

    /** Forgets everything, as when the parent signs out. */
    fun clear() {
        store.clear()
        state.value = ReminderSettings()
    }

    private fun write(time: LocalDateTime): String =
        time
            .atZone(zone())
            .toInstant()
            .toString()

    // A moment ends in Z; a time without one was saved before moments were kept, and is read as it was.
    private fun read(text: String): LocalDateTime =
        if (text.endsWith("Z")) LocalDateTime.ofInstant(Instant.parse(text), zone()) else LocalDateTime.parse(text)

    private fun load(): ReminderSettings {
        fun minutes(key: String) = store.get(key)?.let { Duration.ofMinutes(it.toLong()) }
        val from = store.get(QUIET_FROM)
        val to = store.get(QUIET_TO)
        return ReminderSettings(
            feedAfter = minutes(FEED),
            nappyAfter = minutes(NAPPY),
            forgotAfter = minutes(FORGOT),
            quiet = if (from != null && to != null) QuietHours(LocalTime.parse(from), LocalTime.parse(to)) else null,
            off = OffTurns.of(store.get(OFF)),
        )
    }

    private companion object {
        const val FEED = "feed_after_minutes"
        const val NAPPY = "nappy_after_minutes"
        const val FORGOT = "forgot_after_minutes"
        const val QUIET_FROM = "quiet_from"
        const val QUIET_TO = "quiet_to"
        const val OFF = "night_off"
        const val SHOWN = "shown_"
        const val PENDING = "pending"
        const val LAST_SYNCED = "last_synced"
        const val SEPARATOR = "|"
    }
}

/** The moment [text] tells: one kept as such, or the clock time an older version of the app kept, in [zone]. */
private fun moment(
    text: String,
    zone: ZoneId,
): Instant {
    if (text.endsWith("Z")) return Instant.parse(text)
    return LocalDateTime.parse(text).atZone(zone).toInstant()
}
