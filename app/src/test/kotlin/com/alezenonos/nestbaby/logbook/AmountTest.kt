package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AmountTest {
    @Test
    fun `steps go up and down by ten millilitres`() {
        assertEquals(80, stepAmount(70, up = true))
        assertEquals(60, stepAmount(70, up = false))
    }

    @Test
    fun `the amount stays between zero and the largest bottle`() {
        assertEquals(0, stepAmount(0, up = false))
        assertEquals(MAX_BOTTLE_ML, stepAmount(MAX_BOTTLE_ML, up = true))
    }

    @Test
    fun `breastfeed minutes start at 10 and stay between 1 and 180`() {
        assertEquals(10, START_MINUTES)
        assertEquals(11, stepMinutes(10, up = true))
        assertEquals(180, stepMinutes(180, up = true))
        assertEquals(1, stepMinutes(1, up = false))
    }

    @Test
    fun `solids grams start at 20, move by 5 and stay between 0 and 500`() {
        assertEquals(20, START_GRAMS)
        assertEquals(25, stepGrams(20, up = true))
        assertEquals(15, stepGrams(20, up = false))
        assertEquals(500, stepGrams(500, up = true))
        assertEquals(0, stepGrams(0, up = false))
    }
}
