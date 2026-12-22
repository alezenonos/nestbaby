package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDateTime

/** Expected values come from the logging design: a dose is shown exactly as typed (assurance critical C3). */
class HealthTest {
    @ParameterizedTest(name = "C3 {0} is kept as {1}")
    @CsvSource(
        "'2.5', '2.5'",
        "'2,5', '2.5'",
        "' 2.50 ', '2.50'",
        "'0.125', '0.125'",
        "'10', '10'",
    )
    fun `C3 an amount is kept as typed`(
        typed: String,
        shown: String,
    ) {
        assertEquals(shown, parseAmount(typed))
    }

    @Test
    fun `an edited dose may stay unknown, but not become unknown`() {
        assertEquals("", editedAmount(" ", before = ""))
        assertEquals("2.5", editedAmount("2,5", before = ""))
        assertNull(editedAmount("abc", before = ""))
        assertNull(editedAmount("", before = "2.5"))
        assertNull(editedAmount("", before = null), "a new dose")
    }

    @ParameterizedTest
    @ValueSource(strings = ["", " ", "0", "0.0", "-1", "1e3", "1.2.3", "abc", "2,5,0", ".5", "5."])
    fun `an amount that is not a number above zero is refused`(typed: String) {
        assertNull(parseAmount(typed))
    }

    @Test
    fun `the temperature stepper starts at 37 and moves a tenth at a time`() {
        assertEquals(370, START_TENTHS)
        assertEquals(371, stepTemperature(370, up = true))
        assertEquals(369, stepTemperature(370, up = false))
    }

    @Test
    fun `the temperature stepper stays between 34 and 43`() {
        assertEquals(430, stepTemperature(430, up = true))
        assertEquals(340, stepTemperature(340, up = false))
    }

    @Test
    fun `a temperature reads with one decimal`() {
        assertEquals("37.0", temperatureText(370))
        assertEquals("37.8", temperatureText(378))
        assertEquals("34.0", temperatureText(340))
    }

    @Test
    fun `names already used are offered newest first, once each`() {
        val day = LocalDateTime.of(2026, 12, 18, 0, 0)
        val book =
            Logbook(
                listOf(
                    Entry.Medicine(day.withHour(10), "You", "Paracetamol", "2.5", DoseUnit.ML),
                    Entry.Medicine(day.withHour(11), "You", "Ibuprofen", "2", DoseUnit.ML),
                    Entry.Medicine(day.withHour(12), "Sam", "Paracetamol", "2.5", DoseUnit.ML),
                    Entry.Vaccine(day.withHour(9), "You", "MMR"),
                ),
            )
        assertEquals(listOf("Paracetamol", "Ibuprofen"), book.medicineNames())
        assertEquals(listOf("MMR"), book.vaccineNames())
    }
}
