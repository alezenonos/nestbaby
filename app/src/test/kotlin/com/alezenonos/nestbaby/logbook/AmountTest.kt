package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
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
    fun `solids grams move by 5 and stop at 500`() {
        assertEquals(25, stepGrams(20, up = true))
        assertEquals(15, stepGrams(20, up = false))
        assertEquals(5, stepGrams(10, up = false))
        assertEquals(500, stepGrams(500, up = true))
    }

    @Test
    fun `solids are not weighed until the first tap on plus, which starts at 20`() {
        assertEquals(20, stepGrams(null, up = true))
        assertNull(stepGrams(null, up = false))
    }

    @Test
    fun `stepping the grams down to nothing means not weighed`() {
        assertNull(stepGrams(5, up = false))
        assertNull(stepGrams(0, up = false))
    }

    @Test
    fun `a dose is typed with the digits 0 to 9 only`() {
        // Arabic-Indic two and fullwidth five are digits to some regex engines but not to a parent reading 0-9.
        assertNull(parseAmount("\u0662.5"))
        assertNull(parseAmount("\uFF15"))
        assertEquals("2.5", parseAmount("2,5"))
    }
}
