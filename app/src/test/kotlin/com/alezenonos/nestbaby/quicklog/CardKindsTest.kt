package com.alezenonos.nestbaby.quicklog

import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.YOU
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

// Expected values follow docs/superpowers/specs/2026-12-25-today-cards-design.md.
class CardKindsTest {
    private val friday = LocalDate.of(2026, 12, 25)
    private val lastWeek = friday.minusDays(7).atTime(12, 0)
    private val empty = Logbook(emptyList())

    @Test
    fun `each card offers its own kinds`() {
        val all = LogKind.entries
        assertEquals(
            listOf(LogKind.BREASTFEED, LogKind.BOTTLE, LogKind.SOLIDS),
            empty.cardKinds(Category.FEED, friday, all),
        )
        assertEquals(listOf(LogKind.NAPPY), empty.cardKinds(Category.NAPPY, friday, all))
        assertEquals(
            listOf(LogKind.MEDICINE, LogKind.TEMPERATURE, LogKind.VACCINE, LogKind.GROWTH),
            empty.cardKinds(Category.HEALTH, friday, all),
        )
    }

    @Test
    fun `the feed logged most comes first, and health keeps its order`() {
        val book =
            Logbook(listOf(Entry.Solids(lastWeek, YOU, "Egg"), Entry.Growth(lastWeek, YOU, grams = 9000)))
        assertEquals(LogKind.SOLIDS, book.cardKinds(Category.FEED, friday, LogKind.entries).first())
        assertEquals(LogKind.MEDICINE, book.cardKinds(Category.HEALTH, friday, LogKind.entries).first())
    }

    @Test
    fun `a kind switched off is not offered, and a card can end up with none`() {
        val on = LogKind.entries - LogKind.BREASTFEED - LogKind.NAPPY - LogKind.VACCINE
        assertEquals(listOf(LogKind.BOTTLE, LogKind.SOLIDS), empty.cardKinds(Category.FEED, friday, on))
        assertEquals(emptyList<LogKind>(), empty.cardKinds(Category.NAPPY, friday, on))
        assertEquals(
            listOf(LogKind.MEDICINE, LogKind.TEMPERATURE, LogKind.GROWTH),
            empty.cardKinds(Category.HEALTH, friday, on),
        )
    }
}
