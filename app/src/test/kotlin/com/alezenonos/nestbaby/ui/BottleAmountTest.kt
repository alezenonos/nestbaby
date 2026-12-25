package com.alezenonos.nestbaby.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BottleAmountTest {
    @Test
    fun `a typed amount keeps only the digits 0 to 9, three at most`() {
        assertEquals("300", bottleDigits("300"))
        assertEquals("120", bottleDigits(" 1a2,0"))
        // Arabic-Indic three: a digit to Kotlin, but not one the parent would read back as 3.
        assertEquals("", bottleDigits("٣"))
        assertEquals("300", bottleDigits("3000"))
    }

    @Test
    fun `a bottle can be saved from 1 to 400 ml`() {
        assertFalse(isBottleAmount(0, before = null))
        assertTrue(isBottleAmount(1, before = null))
        assertTrue(isBottleAmount(400, before = null))
        assertFalse(isBottleAmount(401, before = null))
    }

    @Test
    fun `a bottle brought in without an amount or with a larger one may stay as it is`() {
        assertTrue(isBottleAmount(0, before = 0))
        assertTrue(isBottleAmount(450, before = 450))
        assertFalse(isBottleAmount(0, before = 120))
        assertFalse(isBottleAmount(451, before = 450))
    }
}
