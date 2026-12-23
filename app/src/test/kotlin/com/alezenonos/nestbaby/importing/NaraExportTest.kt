package com.alezenonos.nestbaby.importing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Every row here is made up; no real export is ever used as a fixture. */
class NaraExportTest {
    @Test
    fun `reads a formula bottle with its brand, amount, time, zone and author`() {
        val result =
            import(
                row(
                    "Type" to "Bottle Feed",
                    "Start Date/time (Epoch)" to "1797538380000",
                    "Created By Caregiver" to "Sam",
                    "[Bottle Feed] Type" to "Formula",
                    "[Bottle Feed] Formula Name" to "Brand A",
                    "[Bottle Feed] Formula Volume" to "120",
                    "[Bottle Feed] Formula Volume Unit" to "ML",
                    "_activityKey" to "t-bottle",
                ),
            )

        val entry = result.entries.single()
        assertEquals("t-bottle", entry.sourceId)
        assertEquals(Instant.ofEpochMilli(1797538380000), entry.occurredAt)
        assertEquals(ZoneId.of("Europe/Athens"), entry.timeZone)
        assertEquals("Sam", entry.author)
        assertEquals(Bottle(listOf(MilkPortion(Milk.FORMULA, 120.0)), "Brand A"), entry.details)
    }

    @Test
    fun `keeps both parts of a bottle mixing breast milk and formula`() {
        val entry =
            import(
                row(
                    "Type" to "Bottle Feed",
                    "[Bottle Feed] Type" to "Breast Milk Formula",
                    "[Bottle Feed] Breast Milk Volume" to "20",
                    "[Bottle Feed] Breast Milk Volume Unit" to "ML",
                    "[Bottle Feed] Formula Name" to "Brand A",
                    "[Bottle Feed] Formula Volume" to "180",
                    "[Bottle Feed] Formula Volume Unit" to "ML",
                ),
            ).entries.single()

        assertEquals(
            Bottle(listOf(MilkPortion(Milk.BREAST_MILK, 20.0), MilkPortion(Milk.FORMULA, 180.0)), "Brand A"),
            entry.details,
        )
    }

    @Test
    fun `keeps a bottle whose milk type was not recorded`() {
        val entry =
            import(
                row(
                    "Type" to "Bottle Feed",
                    "[Bottle Feed] Volume" to "65",
                    "[Bottle Feed] Volume Unit" to "ML",
                ),
            ).entries.single()

        assertEquals(Bottle(listOf(MilkPortion(Milk.UNSPECIFIED, 65.0)), null), entry.details)
    }

    @Test
    fun `keeps a bottle whose amount was not recorded`() {
        val entry =
            import(
                row("Type" to "Bottle Feed", "[Bottle Feed] Type" to "Breast Milk"),
            ).entries.single()

        assertEquals(Bottle(listOf(MilkPortion(Milk.BREAST_MILK, null)), null), entry.details)
    }

    @Test
    fun `keeps both milks of a mixed bottle when an amount was not recorded`() {
        val entry =
            import(
                row(
                    "Type" to "Bottle Feed",
                    "[Bottle Feed] Type" to "Breast Milk Formula",
                    "[Bottle Feed] Formula Volume" to "180",
                    "[Bottle Feed] Formula Volume Unit" to "ML",
                ),
            ).entries.single()

        assertEquals(
            Bottle(listOf(MilkPortion(Milk.BREAST_MILK, null), MilkPortion(Milk.FORMULA, 180.0)), null),
            entry.details,
        )
    }

    @Test
    fun `skips a bottle measured in a unit other than millilitres`() {
        val result =
            import(
                row(
                    "Type" to "Bottle Feed",
                    "[Bottle Feed] Type" to "Formula",
                    "[Bottle Feed] Formula Volume" to "4",
                    "[Bottle Feed] Formula Volume Unit" to "OZ",
                    "_activityKey" to "t-oz",
                ),
            )

        assertTrue(result.entries.isEmpty())
        assertEquals(listOf(SkippedRow("t-oz", "unsupported unit OZ")), result.skipped)
    }

    @Test
    fun `reads breastfeed sides and seconds, ignoring the manual-entry marker`() {
        val entry =
            import(
                row(
                    "Type" to "Breastfeed",
                    "[Breastfeed] Begin Side" to "RIGHT",
                    "[Breastfeed] End Side" to "LEFT.nonTimer",
                    "[Breastfeed] Left Duration (Seconds)" to "240",
                    "[Breastfeed] Right Duration (Seconds)" to "600",
                ),
            ).entries.single()

        assertEquals(Breastfeed(Side.RIGHT, Side.LEFT, leftSeconds = 240, rightSeconds = 600), entry.details)
    }

    @Test
    fun `reads one food per line and the meal`() {
        val entry =
            import(
                row(
                    "Type" to "Solid Feed",
                    "Note" to "Ate a little",
                    "[Solid Feed] Food" to "Bread\n\n Lentils",
                    "[Solid Feed] Meal" to "LUNCH",
                ),
            ).entries.single()

        assertEquals(Solids(listOf("Bread", "Lentils"), Meal.LUNCH), entry.details)
        assertEquals("Ate a little", entry.note)
    }

    @Test
    fun `solids without a food are read, as they were eaten`() {
        val result = import(row("Type" to "Solid Feed", "[Solid Feed] Meal" to "LUNCH"))
        assertEquals(Solids(emptyList(), Meal.LUNCH), result.entries.single().details)
    }

    @Test
    fun `counts the babies the rows belong to`() {
        val wet = arrayOf("Type" to "Diaper", "[Diaper] Type" to "Wet")
        val first = row(*wet, "_profileKey" to "baby-1")
        assertEquals(1, import(first, first, row(*wet)).babies)
        assertEquals(2, import(first, row(*wet, "_profileKey" to "baby-2")).babies)
    }

    @Test
    fun `maps every nappy kind and keeps blowout, colour and texture`() {
        val kinds =
            mapOf(
                "Wet" to NappyKind.WET,
                "Dirty" to NappyKind.DIRTY,
                "Dirty Wet" to NappyKind.BOTH,
                "Dry" to NappyKind.DRY,
            )
        kinds.forEach { (source, kind) ->
            val entry = import(row("Type" to "Diaper", "[Diaper] Type" to source)).entries.single()
            assertEquals(Nappy(kind, blowout = false, colour = null, texture = null), entry.details)
        }

        val detailed =
            import(
                row(
                    "Type" to "Diaper",
                    "Photo" to "abc.jpg",
                    "[Diaper] Type" to "Dirty",
                    "[Diaper] Detail" to "Blowout",
                    "[Diaper] Dirty Color" to "YELLOW",
                    "[Diaper] Dirty Texture" to "RUN",
                ),
            ).entries.single()
        assertEquals(Nappy(NappyKind.DIRTY, blowout = true, colour = "YELLOW", texture = "RUN"), detailed.details)
        assertEquals("abc.jpg", detailed.photo)
    }

    @Test
    fun `reads several medicines with and without a dose`() {
        val entry =
            import(
                row(
                    "Type" to "Medical",
                    "[Medical] Medication" to "Drops A, 2 (DROP)\nSyrup B, 2.5 (ML)\nVitamin C",
                ),
            ).entries.single()

        assertEquals(
            Medicine(listOf(Dose("Drops A", 2.0, "DROP"), Dose("Syrup B", 2.5, "ML"), Dose("Vitamin C", null, null))),
            entry.details,
        )
    }

    @Test
    fun `reads a temperature in Celsius`() {
        val entry =
            import(
                row(
                    "Type" to "Medical",
                    "[Medical] Temperature" to "37.4",
                    "[Medical] Temperature Unit" to "C",
                ),
            ).entries.single()

        assertEquals(Temperature(37.4), entry.details)
    }

    // Issue 106: 98.6 °F is 37 °C and 212 °F is 100 °C by definition of the scales.
    @Test
    fun `converts a temperature in Fahrenheit`() {
        fun read(fahrenheit: String) =
            import(
                row(
                    "Type" to "Medical",
                    "[Medical] Temperature" to fahrenheit,
                    "[Medical] Temperature Unit" to "F",
                ),
            ).entries.single().details as Temperature

        assertEquals(37.0, read("98.6").celsius, 0.0001)
        assertEquals(100.0, read("212").celsius, 0.0001)
    }

    @Test
    fun `skips a temperature in a unit it does not know`() {
        val row =
            row(
                "Type" to "Medical",
                "[Medical] Temperature" to "310",
                "[Medical] Temperature Unit" to "K",
                "_activityKey" to "t-k",
            )
        assertEquals(listOf(SkippedRow("t-k", "unsupported unit K")), import(row).skipped)
    }

    @Test
    fun `skips a medical row with neither medicine nor temperature`() {
        val result = import(row("Type" to "Medical", "_activityKey" to "t-empty"))

        assertEquals(listOf(SkippedRow("t-empty", "no medicine or temperature")), result.skipped)
    }

    @Test
    fun `skips a medical row holding both a medicine and a temperature rather than lose one`() {
        val result =
            import(
                row(
                    "Type" to "Medical",
                    "[Medical] Medication" to "Syrup B",
                    "[Medical] Temperature" to "38.0",
                    "[Medical] Temperature Unit" to "C",
                    "_activityKey" to "t-both",
                ),
            )

        assertEquals(listOf(SkippedRow("t-both", "both medicine and temperature")), result.skipped)
    }

    @Test
    fun `reads one vaccine per line`() {
        val entry = import(row("Type" to "Vaccine", "[Vaccine] Vaccine" to "DTaP\nHib")).entries.single()

        assertEquals(Vaccine(listOf("DTaP", "Hib")), entry.details)
    }

    @Test
    fun `turns baby firsts and milestones into memories on the local date`() {
        val result =
            import(
                row(
                    "Type" to "Baby First",
                    // 2026-11-06 22:00 UTC is already 7 November in Athens.
                    "Start Date/time (Epoch)" to "1794002400000",
                    "Note" to "Said it twice",
                    "Photo" to "first.jpg",
                    "[Baby First] Baby First" to "First word",
                    "_activityKey" to "t-first",
                ),
                row("Type" to "Milestone", "[Milestone] Milestone" to "Rolls over"),
            )

        assertTrue(result.entries.isEmpty())
        val first = result.memories[0]
        assertEquals("t-first", first.sourceId)
        assertEquals("First word", first.title)
        assertEquals(LocalDate.of(2026, 11, 7), first.occurredOn)
        assertEquals("Said it twice", first.note)
        assertEquals("first.jpg", first.photo)
        assertEquals("Rolls over", result.memories[1].title)
    }

    @Test
    fun `reads the baby profile`() {
        val result =
            import(
                row(
                    "Type" to "Profile",
                    "Profile Name" to "Mia",
                    "Time Zone" to "",
                    "[Profile] Birth Date" to "2025-12-01",
                    "[Profile] Sex" to "FEMALE",
                ),
            )

        assertEquals(ImportedChild("Mia", LocalDate.of(2025, 12, 1), "FEMALE"), result.child)
    }

    @Test
    fun `reads the measurements of one growth row together`() {
        val entry =
            import(
                row(
                    "Type" to "Growth",
                    "Note" to "At the clinic",
                    "[Growth] Weight" to "5.24",
                    "[Growth] Weight Unit" to "KG",
                    "[Growth] Height" to "58",
                    "[Growth] Height Unit" to "CM",
                    "[Growth] Head Size" to "38.5",
                    "[Growth] Head Size Unit" to "CM",
                ),
            ).entries.single()

        assertEquals(Growth(kilograms = 5.24, lengthCm = 58.0, headCm = 38.5), entry.details)
        assertEquals("At the clinic", entry.note)
    }

    @Test
    fun `reads a growth row with one measurement`() {
        val entry =
            import(
                row("Type" to "Growth", "[Growth] Head Size" to "38.5", "[Growth] Head Size Unit" to "CM"),
            ).entries.single()

        assertEquals(Growth(kilograms = null, lengthCm = null, headCm = 38.5), entry.details)
    }

    @Test
    fun `skips growth in other units, or with nothing measured`() {
        val result =
            import(
                row(
                    "Type" to "Growth",
                    "[Growth] Weight" to "11.5",
                    "[Growth] Weight Unit" to "LB",
                    "_activityKey" to "t-lb",
                ),
                row(
                    "Type" to "Growth",
                    "[Growth] Height" to "23",
                    "[Growth] Height Unit" to "IN",
                    "_activityKey" to "t-in",
                ),
                row("Type" to "Growth", "_activityKey" to "t-none"),
            )

        assertTrue(result.entries.isEmpty())
        val expected =
            listOf(
                SkippedRow("t-lb", "unsupported unit LB"),
                SkippedRow("t-in", "unsupported unit IN"),
                SkippedRow("t-none", "growth without a measurement"),
            )
        assertEquals(expected, result.skipped)
    }

    @Test
    fun `skips a number no measurement can have, and keeps going`() {
        val weights = listOf("NaN", "Infinity", "1e309", "5.24")
        val rows =
            weights.map {
                row("Type" to "Growth", "[Growth] Weight" to it, "[Growth] Weight Unit" to "KG", "_activityKey" to it)
            }
        val result = import(*rows.toTypedArray())

        assertEquals(listOf("5.24"), result.entries.map { it.sourceId })
        assertEquals(weights.take(3).map { SkippedRow(it, "unreadable number $it") }, result.skipped)
    }

    @Test
    fun `sets sleep aside with its fields`() {
        val aside =
            import(
                row("Type" to "Sleep", "[Sleep] Duration (Seconds)" to "3600", "_activityKey" to "t-s"),
            ).setAside.single()

        assertEquals("t-s", aside.sourceId)
        assertEquals("Sleep", aside.type)
        assertEquals("3600", aside.fields["[Sleep] Duration (Seconds)"])
        assertEquals(false, aside.fields.containsKey("[Sleep] End Date/time"))
    }

    @Test
    fun `skips a row of a type it does not know`() {
        val result = import(row("Type" to "Pump", "_activityKey" to "t-pump"))

        assertEquals(listOf(SkippedRow("t-pump", "unknown type Pump")), result.skipped)
    }

    @Test
    fun `skips a row whose values cannot be read, and keeps going`() {
        val result =
            import(
                row("Type" to "Diaper", "[Diaper] Type" to "Sparkly", "_activityKey" to "t-bad"),
                row("Type" to "Diaper", "[Diaper] Type" to "Wet", "_activityKey" to "t-good"),
            )

        assertEquals(listOf("t-good"), result.entries.map { it.sourceId })
        assertEquals(listOf(SkippedRow("t-bad", "unknown nappy kind Sparkly")), result.skipped)
    }

    @Test
    fun `ignores a blank line rather than report it as skipped`() {
        val result =
            import(
                row("Type" to "Diaper", "[Diaper] Type" to "Wet", "_activityKey" to "t-wet"),
                "",
                row("Type" to "Diaper", "[Diaper] Type" to "Dirty", "_activityKey" to "t-dirty"),
            )

        assertEquals(listOf("t-wet", "t-dirty"), result.entries.map { it.sourceId })
        assertTrue(result.skipped.isEmpty())
    }

    @Test
    fun `refuses a file that is not this export`() {
        assertThrows<IllegalArgumentException> { readNaraExport("Date,Amount\n2026-01-01,5\n") }
    }

    @Test
    fun `lists which photos were found in the saved folder and which are missing`() {
        val result =
            import(
                row("Type" to "Diaper", "[Diaper] Type" to "Wet", "Photo" to "a.jpg"),
                row("Type" to "Baby First", "[Baby First] Baby First" to "Smile", "Photo" to "b.jpg"),
                row("Type" to "Diaper", "[Diaper] Type" to "Wet"),
            )

        assertEquals(
            PhotoMatch(found = setOf("a.jpg"), missing = setOf("b.jpg")),
            result.matchPhotos(setOf("a.jpg", "other.jpg")),
        )
    }

    private fun import(vararg rows: String): ImportResult {
        val header = HEADER.joinToString(",") { quote(it) }
        return readNaraExport((listOf(header) + rows).joinToString("\n"))
    }

    private fun row(vararg values: Pair<String, String>): String {
        val defaults =
            mapOf(
                "Profile Name" to "Mia",
                "Start Date/time (Epoch)" to "1797500000000",
                "Created By Caregiver" to "Alex",
                "Last Updated By Caregiver" to "Alex",
                "Time Zone" to "Europe/Athens",
                "_activityKey" to "t-${values.hashCode()}",
            )
        val fields = defaults + values
        values.forEach { (name, _) -> require(name in HEADER) { "unknown column $name" } }
        return HEADER.joinToString(",") { quote(fields[it].orEmpty()) }
    }

    private fun quote(value: String) = if (value.isEmpty()) "" else "\"" + value.replace("\"", "\"\"") + "\""

    private companion object {
        val HEADER =
            listOf(
                "Type",
                "Profile Name",
                "Start Date/time",
                "Start Date/time (Epoch)",
                "Created By Caregiver",
                "Last Updated By Caregiver",
                "Note",
                "Photo",
                "Time Zone",
                "[Bottle Feed] Type",
                "[Bottle Feed] Breast Milk Volume",
                "[Bottle Feed] Breast Milk Volume Unit",
                "[Bottle Feed] Formula Name",
                "[Bottle Feed] Formula Volume",
                "[Bottle Feed] Formula Volume Unit",
                "[Bottle Feed] Volume",
                "[Bottle Feed] Volume Unit",
                "[Diaper] Type",
                "[Diaper] Detail",
                "[Diaper] Dirty Color",
                "[Diaper] Dirty Texture",
                "[Medical] Medication",
                "[Medical] Temperature",
                "[Medical] Temperature Unit",
                "[Solid Feed] Food",
                "[Solid Feed] Meal",
                "[Breastfeed] Begin Side",
                "[Breastfeed] End Side",
                "[Breastfeed] Left Duration (Seconds)",
                "[Breastfeed] Right Duration (Seconds)",
                "[Baby First] Baby First",
                "[Growth] Head Size",
                "[Growth] Head Size Unit",
                "[Growth] Height",
                "[Growth] Height Unit",
                "[Growth] Weight",
                "[Growth] Weight Unit",
                "[Vaccine] Vaccine",
                "[Milestone] Milestone",
                "[Sleep] Duration (Seconds)",
                "[Sleep] End Date/time",
                "[Sleep] End Date/time (Epoch)",
                "[Profile] Birth Date",
                "[Profile] Birth Date (Adjusted)",
                "[Profile] Sex",
                "[Profile] Type",
                "_familyKey",
                "_profileKey",
                "_activityKey",
            )
    }
}
