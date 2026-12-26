package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Issue 185: each parent's change is kept, and fields that say one thing between them never mix. */
class MergedDetailsTest {
    private fun merged(
        stored: String,
        before: String?,
        after: String,
        expected: String,
    ) = assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(mergedDetails(stored, before, after)))

    @Test
    fun `a field only the other parent changed stays as they left it`() =
        merged(
            stored = """{"name":"Calpol","amount":"2","unit":"ml"}""",
            before = """{"name":"Calpol","amount":"5","unit":"ml"}""",
            after = """{"name":"Nurofen","amount":"5","unit":"ml"}""",
            expected = """{"name":"Nurofen","amount":"2","unit":"ml"}""",
        )

    // 250 mg corrected by one parent, 5 ml by the other: 250 ml would be a dose nobody typed.
    @Test
    fun `an amount never gets the other parent's unit`() {
        merged(
            stored = """{"name":"Calpol","amount":"250","unit":"mg"}""",
            before = """{"name":"Calpol","amount":"4","unit":"ml"}""",
            after = """{"name":"Calpol","amount":"5","unit":"ml"}""",
            expected = """{"name":"Calpol","amount":"5","unit":"ml"}""",
        )
        merged(
            stored = """{"name":"Calpol","amount":"3","unit":"ml"}""",
            before = """{"name":"Calpol","amount":"4","unit":"ml"}""",
            after = """{"name":"Calpol","amount":"4","unit":"drops"}""",
            expected = """{"name":"Calpol","amount":"4","unit":"drops"}""",
        )
    }

    @Test
    fun `a bottle changed to breast milk does not keep a formula's brand`() =
        merged(
            stored = """{"ml":90,"milk":"formula","brand":"Aptamil","variation":"1"}""",
            before = """{"ml":120,"milk":"formula"}""",
            after = """{"ml":120,"milk":"expressed"}""",
            expected = """{"ml":90,"milk":"expressed"}""",
        )

    @Test
    fun `a nappy changed to wet does not keep the look of a dirty one`() =
        merged(
            stored = """{"kind":"dirty","rash":true,"texture":"soft","colour":"green"}""",
            before = """{"kind":"dirty","rash":false}""",
            after = """{"kind":"wet","rash":false}""",
            expected = """{"kind":"wet","rash":true}""",
        )

    @Test
    fun `a field that was cleared goes, and one that was added comes`() =
        merged(
            stored = """{"ml":90,"milk":"formula","note":"slow","imported":{"note":"x"}}""",
            before = """{"ml":90,"milk":"formula","note":"slow"}""",
            after = """{"ml":90,"milk":"formula","brand":"Aptamil"}""",
            expected = """{"ml":90,"milk":"formula","brand":"Aptamil","imported":{"note":"x"}}""",
        )

    @Test
    fun `without the entry as the edit began the form is saved whole, and what an import kept stays`() =
        merged(
            stored = """{"ml":90,"milk":"formula","note":"slow","imported":{"note":"x"}}""",
            before = null,
            after = """{"ml":60,"milk":"formula"}""",
            expected = """{"ml":60,"milk":"formula","imported":{"note":"x"}}""",
        )

    // A growth entry with no measurement cannot be shown, so it would vanish from the log.
    @Test
    fun `C4 one parent removing the weight and the other the length leaves the later one's entry`() {
        val both = """{"grams":5240,"length_mm":580}"""
        val weightOnly = """{"grams":5240}"""
        merged(stored = """{"length_mm":580}""", before = both, after = weightOnly, expected = weightOnly)
        merged(
            stored = """{"length_mm":580,"imported":{"note":"x"}}""",
            before = both,
            after = weightOnly,
            expected = """{"grams":5240,"imported":{"note":"x"}}""",
        )
    }

    @Test
    fun `a side was ended meanwhile only when both ended one that was running`() {
        val running = """{"side":"left"}"""
        val five = """{"side":"left","minutes":5}"""
        val ten = """{"side":"left","minutes":10}"""
        assertTrue(endedMeanwhile(stored = five, before = running, after = ten))
        assertFalse(endedMeanwhile(stored = running, before = running, after = ten))
        assertFalse(endedMeanwhile(stored = five, before = running, after = """{"side":"right"}"""))
        assertFalse(endedMeanwhile(stored = five, before = five, after = ten))
        assertFalse(endedMeanwhile(stored = "broken", before = running, after = ten))
    }

    @Test
    fun `details that cannot be read never replace ones that can`() {
        assertEquals("""{"ml":60}""", mergedDetails("broken", """{"ml":90}""", """{"ml":60}"""))
        assertEquals("""{"ml":90}""", mergedDetails("""{"ml":90}""", """{"ml":90}""", "broken"))
    }
}
