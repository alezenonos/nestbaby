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

    // Issue 104. The limits are the ones put to the owner: they catch typing slips and advise nothing.
    @ParameterizedTest(name = "{0} {1} is saved without a question")
    @CsvSource(
        "20, ML",
        "500, MG",
        "50, DROPS",
        "5, SACHET",
        "5, TABLET",
        "0.01, ML",
        "2.5, ML",
        "0.25, TABLET",
        "'', ML",
    )
    fun `an everyday dose asks nothing`(
        amount: String,
        unit: DoseUnit,
    ) = assertNull(doseQuestion(amount, unit))

    @ParameterizedTest(name = "C3 {0} {1} asks first")
    @CsvSource(
        "20.1, ML, 20.1 ml is a lot. Is that right?",
        "25, ML, 25 ml is a lot. Is that right?",
        "501, MG, 501 mg is a lot. Is that right?",
        "51, DROPS, 51 drops is a lot. Is that right?",
        "6, SACHET, 6 sachets is a lot. Is that right?",
        "99999999, TABLET, 99999999 tablets is a lot. Is that right?",
        "0.001, ML, 0.001 ml is very little. Is that right?",
        "0.009, TABLET, 0.009 tablets is very little. Is that right?",
    )
    fun `an unusual dose asks before it is saved`(
        amount: String,
        unit: DoseUnit,
        question: String,
    ) = assertEquals(question, doseQuestion(amount, unit))

    @Test
    fun `C3 a dose already logged is not asked about again, unless its amount or unit changes`() {
        val logged = Entry.Medicine(LocalDateTime.of(2026, 12, 18, 9, 0), YOU, "Syrup", "25", DoseUnit.ML)
        assertNull(doseQuestion("25", DoseUnit.ML, logged))
        assertEquals("26 ml is a lot. Is that right?", doseQuestion("26", DoseUnit.ML, logged))
        assertEquals("25 tablets is a lot. Is that right?", doseQuestion("25", DoseUnit.TABLET, logged))
    }

    @ParameterizedTest(name = "C3 {0} {1} reads {2}")
    @CsvSource(
        "1, TABLET, 1 tablet",
        "2, TABLET, 2 tablets",
        "0.5, TABLET, 0.5 tablets",
        "1.0, SACHET, 1.0 sachet",
        "2, SACHET, 2 sachets",
        "1, DROPS, 1 drop",
        "3, DROPS, 3 drops",
        "1, ML, 1 ml",
        "2.50, ML, 2.50 ml",
        "120, MG, 120 mg",
    )
    fun `C3 a dose reads in the singular only for one`(
        amount: String,
        unit: DoseUnit,
        text: String,
    ) = assertEquals(text, Entry.Medicine(LocalDateTime.of(2026, 12, 18, 9, 0), YOU, "Syrup", amount, unit).detail)
}
