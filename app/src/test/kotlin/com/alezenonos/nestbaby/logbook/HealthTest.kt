package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

/** Expected values come from the logging design: a dose is shown exactly as typed (assurance critical C3). */
class HealthTest {
    @ParameterizedTest
    @CsvSource(
        "'2.5', '2.5'",
        "'2,5', '2.5'",
        "' 2.50 ', '2.50'",
        "'0.125', '0.125'",
        "'10', '10'",
    )
    fun `an amount is kept as typed`(
        typed: String,
        shown: String,
    ) {
        assertEquals(shown, parseAmount(typed))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", " ", "0", "0.0", "-1", "1e3", "1.2.3", "abc", "2,5,0", ".5", "5."])
    fun `an amount that is not a number above zero is refused`(typed: String) {
        assertNull(parseAmount(typed))
    }
}
