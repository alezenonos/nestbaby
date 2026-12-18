package com.alezenonos.nestbaby.logbook

import java.time.LocalDate
import java.time.LocalDateTime

/** The draft's sample baby: no real family data exists until sign-in and sync are built. */
object SampleBaby {
    const val NAME = "Mia"
    val born: LocalDate = LocalDate.of(2026, 10, 16)
}

/** A memory: a moment in the parents' own words. */
data class Memory(
    val title: String,
    val date: LocalDate,
    val by: String,
    val text: String,
)

/** Sample memories for the draft. */
val sampleMemories =
    listOf(
        Memory(
            "First smile",
            LocalDate.of(2026, 12, 18),
            "Sam",
            "Smiled at Sam during bath time, then again at Grandma on the video call.",
        ),
        Memory(
            "First walk by the sea",
            LocalDate.of(2026, 12, 6),
            "You",
            "Slept the whole way there and woke up for the waves.",
        ),
        Memory("Came home", LocalDate.of(2026, 10, 19), "You", "Three days old. The cat was not impressed."),
    )

/** A sample day of entries ending just before [now], so the draft looks lived in whenever it opens. */
@Suppress("MagicNumber") // Sample offsets, in minutes before now.
fun sampleLogbook(now: LocalDateTime): Logbook {
    fun ago(minutes: Long) = now.minusMinutes(minutes)
    return Logbook(
        listOf(
            Entry.Bottle(ago(25), "You", 70, Milk.FORMULA),
            Entry.Medicine(ago(120), "You", "Paracetamol", "2.5", DoseUnit.ML),
            Entry.Temperature(ago(135), "You", 37.9),
            Entry.Nappy(ago(215), "Sam", NappyKind.WET, rash = false),
            Entry.Breastfeed(ago(295), "You", Side.LEFT, 14),
            Entry.Nappy(ago(330), "Sam", NappyKind.DIRTY, rash = false),
            Entry.Bottle(ago(420), "Sam", 90, Milk.EXPRESSED),
            Entry.Solids(ago(1310), "Sam", "Pear purée", 20),
        ),
    )
}
