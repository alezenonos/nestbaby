package com.alezenonos.nestbaby.logbook

import java.io.Serializable
import java.time.LocalDate

/** The longest texts the health profile takes, as the server allows. */
const val HEALTH_NAME_LIMIT = 100
const val HEALTH_NOTE_LIMIT = 500
const val CREAM_LIMIT = 100
const val CREAM_WHEN_LIMIT = 200

/** What an item of the baby's health profile is. [key] is how it is saved. */
enum class HealthKind(
    val key: String,
) {
    ALLERGY("allergy"),
    CONDITION("condition"),
}

/**
 * An allergy or a condition of the baby, in the parents' own words. [note] is what someone looking after the
 * baby should do; [cream] and [creamWhen] are the care note of a condition. All three may be empty. Guests
 * see it while it is [shared] and has not ended. [endedOn] is when a condition got better.
 */
data class HealthItem(
    val kind: HealthKind,
    val name: String,
    val note: String = "",
    val cream: String = "",
    val creamWhen: String = "",
    val shared: Boolean,
    val endedOn: LocalDate? = null,
    val id: String = newId(),
) : Serializable {
    /** The care note in one line, empty when there is none. */
    val care: String get() = listOf(cream, creamWhen).filter { it.isNotBlank() }.joinToString(" · ")

    val canSave: Boolean get() = name.isNotBlank()

    private companion object {
        private const val serialVersionUID = 1L
    }
}

/** This item with the spaces around its texts taken off, as it is saved. */
fun HealthItem.tidied(): HealthItem {
    val trimmed = copy(name = name.trim(), note = note.trim())
    return trimmed.copy(cream = cream.trim(), creamWhen = creamWhen.trim())
}

fun List<HealthItem>.allergies(): List<HealthItem> = filter { it.kind == HealthKind.ALLERGY }.byName()

fun List<HealthItem>.currentConditions(): List<HealthItem> = conditions().filter { it.endedOn == null }.byName()

/** The conditions that got better, the latest first. */
fun List<HealthItem>.pastConditions(): List<HealthItem> {
    val past = conditions().filter { it.endedOn != null }
    return past.sortedByDescending { it.endedOn }
}

/** Whether guests see all the allergies, and so a new one too: they do unless a parent turned that off. */
fun List<HealthItem>.allergiesShared(): Boolean = allergies().all { it.shared }

/**
 * What guests see of the allergies. One may differ from the rest, brought in from a copy or added on a phone
 * without signal, and then it says so: a parent must not think that a carer knows about a hidden one.
 */
fun List<HealthItem>.allergySharing(): String {
    val all = allergies()
    return when (val seen = all.count { it.shared }) {
        all.size -> "They see each allergy and what to do"
        0 -> "Only parents see allergies"
        else -> "Guests see $seen of ${all.size}. Turn on to share them all"
    }
}

/** How much the profile holds, for the Family tab, which does not name any of it. */
fun List<HealthItem>.profileSummary(): String =
    listOfNotNull(
        counted(allergies().size, "allergy", "allergies"),
        counted(currentConditions().size, "current condition", "current conditions"),
    ).joinToString(", ").ifEmpty { "Allergies and conditions" }

private fun counted(
    count: Int,
    one: String,
    many: String,
): String? = if (count == 0) null else "$count ${if (count == 1) one else many}"

private fun List<HealthItem>.conditions() = filter { it.kind == HealthKind.CONDITION }

private fun List<HealthItem>.byName() = sortedBy { it.name.lowercase() }
