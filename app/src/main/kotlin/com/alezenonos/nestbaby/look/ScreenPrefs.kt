package com.alezenonos.nestbaby.look

import com.alezenonos.nestbaby.reminders.KeyValues
import com.alezenonos.nestbaby.reminders.within
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime

/** When this phone's screens are dark, with the [label] a parent picks it by. */
enum class ScreenChoice(
    val label: String,
) {
    PHONE("Same as the phone"),
    LIGHT("Always light"),
    DARK("Always dark"),
    NIGHT("Dark at night"),
}

private val NIGHT_BEGINS = LocalTime.parse("19:00")
private val NIGHT_ENDS = LocalTime.parse("07:00")

/** One phone's screen: its [choice], and the hours of the night, which only [ScreenChoice.NIGHT] uses. */
data class ScreenSettings(
    val choice: ScreenChoice = ScreenChoice.PHONE,
    val from: LocalTime = NIGHT_BEGINS,
    val to: LocalTime = NIGHT_ENDS,
) {
    /** What the Family tab says about it. */
    val summary: String
        get() = if (choice == ScreenChoice.NIGHT) "${choice.label}, $from to $to" else choice.label

    /**
     * Whether the phone shows a dark screen while the app starts; null leaves it to the phone. The phone draws
     * that moment before the app can look at the clock, so with [ScreenChoice.NIGHT] it is dark by day too.
     */
    val opensDark: Boolean?
        get() =
            when (choice) {
                ScreenChoice.PHONE -> null
                ScreenChoice.LIGHT -> false
                ScreenChoice.DARK, ScreenChoice.NIGHT -> true
            }

    /** Whether the screens are dark [at] this time, on a phone that is itself dark or not. */
    fun isDark(
        phoneIsDark: Boolean,
        at: LocalTime,
    ): Boolean =
        when (choice) {
            ScreenChoice.PHONE -> phoneIsDark
            ScreenChoice.LIGHT -> false
            ScreenChoice.DARK -> true
            ScreenChoice.NIGHT -> at.within(from, to)
        }
}

/** This phone's screen choice. Not synced to the server, and kept when the parent signs out. */
class ScreenPrefs(
    private val store: KeyValues,
) {
    private val state = MutableStateFlow(load())

    /** The current choice; the phone's own look until the parent picks another. */
    val settings: StateFlow<ScreenSettings> = state.asStateFlow()

    /** Keeps [settings] and tells its watchers. */
    fun save(settings: ScreenSettings) {
        store.put(CHOICE, settings.choice.name)
        store.put(FROM, settings.from.toString())
        store.put(TO, settings.to.toString())
        state.value = settings
    }

    private fun load(): ScreenSettings {
        val first = ScreenSettings()
        return ScreenSettings(
            ScreenChoice.entries.find { it.name == store.get(CHOICE) } ?: first.choice,
            store.get(FROM)?.let(LocalTime::parse) ?: first.from,
            store.get(TO)?.let(LocalTime::parse) ?: first.to,
        )
    }

    private companion object {
        const val CHOICE = "screen"
        const val FROM = "night_from"
        const val TO = "night_to"
    }
}
