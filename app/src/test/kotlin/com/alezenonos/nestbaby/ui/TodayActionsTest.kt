package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.quicklog.LogKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Design, Today's cards (2026-12-25): the + on a card. */
class TodayActionsTest {
    @Test
    fun `the + of a card opens the short sheet of that card, and there is one for each`() {
        val opened = mutableListOf<Over>()
        val actions = TodayActions(onAdd = { card -> opened += Over.entries.single { it.card == card } })

        listOf(Category.FEED, Category.NAPPY, Category.HEALTH).forEach { actions.adding(it)?.invoke() }

        assertEquals(listOf(Over.FEED_SHEET, Over.NAPPY_SHEET, Over.HEALTH_SHEET), opened)
    }

    @Test
    fun `a card has no + once everything it offers is switched off on this phone`() {
        val feeds = setOf(LogKind.BREASTFEED, LogKind.BOTTLE, LogKind.SOLIDS)

        assertNotNull(TodayActions(hidden = feeds - LogKind.SOLIDS).adding(Category.FEED))
        assertNull(TodayActions(hidden = feeds).adding(Category.FEED))
        assertNotNull(TodayActions(hidden = feeds).adding(Category.NAPPY))
    }
}
