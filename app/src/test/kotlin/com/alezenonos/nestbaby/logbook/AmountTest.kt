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
}
