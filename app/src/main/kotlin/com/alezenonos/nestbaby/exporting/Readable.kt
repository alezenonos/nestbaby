package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.importedExtras
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** The columns of an entry that are for people. What was not recorded is blank. */
internal data class Readable(
    val detail: String = "",
    val amount: String = "",
    val note: String = "",
)

/** This entry in words; [details] is its row's, which may keep a note from an import the app does not show. */
internal fun Entry.readable(details: String): Readable =
    when (this) {
        is Entry.Bottle -> Readable(copy(note = "").detail, volume, note)
        is Entry.Breastfeed -> Readable(side.label.capitalised(), length)
        is Entry.Solids -> Readable(food, eaten, marksAnd(importedNote(details)))
        is Entry.Nappy -> Readable("${kind.label.capitalised()} · ${copy(note = "").detail}", note = note)
        is Entry.Medicine -> Readable(name, dose)
        is Entry.Temperature -> Readable(amount = detail)
        is Entry.Vaccine -> Readable(name)
        is Entry.Growth -> Readable(amount = detail)
        is Entry.Cream -> Readable(name)
    }.let { if (it.note.isBlank()) it.copy(note = importedNote(details)) else it }

private val Entry.Bottle.volume get() = if (millilitres > 0) "$millilitres ml" else ""

private val Entry.Solids.eaten get() = listOfNotNull(size?.label, grams?.let { "$it g" }).joinToString(", ")

private fun Entry.Solids.marksAnd(note: String) =
    (marks.map { "${it.food}: ${it.text}" } + note).filter { it.isNotBlank() }.joinToString(". ")

private val Entry.Breastfeed.length get() = if (minutes == 0 && ended == null) "" else detail

private val Entry.Medicine.dose get() = if (amount.isBlank()) "" else detail

private fun String.capitalised() = replaceFirstChar { it.uppercase() }

private fun importedNote(details: String): String =
    runCatching { importedExtras(details)["note"]?.jsonPrimitive?.contentOrNull }.getOrNull().orEmpty()
