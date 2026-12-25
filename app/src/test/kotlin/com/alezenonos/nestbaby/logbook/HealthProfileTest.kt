package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** The health profile kept in the phone's database. Everything here is made up. */
@OptIn(ExperimentalCoroutinesApi::class)
class HealthProfileTest {
    private data class Context(
        override val authorId: String = "user-me",
        override val familyId: String = "family-1",
        override val childId: String = "child-1",
    ) : LogContext {
        override fun nameOf(userId: String) = "Someone"
    }

    /** Stands in for the phone's table: rows by family and child, recording each edit. */
    private class FakeTable : HealthTable {
        val stored = MutableStateFlow(emptyList<HealthRow>())
        val edits = mutableListOf<Pair<String, Map<String, String?>>>()

        override fun rows(
            familyId: String,
            childId: String,
        ): Flow<List<HealthRow>> {
            val ofChild = { rows: List<HealthRow> -> rows.filter { it.familyId == familyId && it.childId == childId } }
            return stored.map(ofChild)
        }

        override suspend fun insert(row: HealthRow) {
            stored.value += row
        }

        override suspend fun update(
            id: String,
            changes: Map<String, String?>,
        ) {
            edits += id to changes
            val audience = changes["audience"] ?: return
            stored.value = stored.value.map { if (it.id == id) it.copy(audience = audience) else it }
        }

        override suspend fun delete(id: String) {
            stored.value = stored.value.filterNot { it.id == id }
        }
    }

    private val table = FakeTable()
    private val context = MutableStateFlow<LogContext?>(Context())

    private fun profileTest(body: suspend CoroutineScope.(HealthProfile) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            backgroundScope.body(HealthProfile(table, context, backgroundScope))
        }

    private val egg = HealthItem(HealthKind.ALLERGY, "Egg", note = "Call us", shared = true, id = "egg")
    private val milk = HealthItem(HealthKind.ALLERGY, "Milk", shared = false, id = "milk")
    private val rash =
        HealthItem(
            HealthKind.CONDITION,
            "Nappy rash",
            cream = "Barrier cream",
            creamWhen = "At every change",
            shared = false,
            id = "rash",
        )

    @Test
    fun `what a parent adds is saved for the family and its baby, and shown as it was`() =
        profileTest { profile ->
            profile.add(egg)
            profile.add(rash)
            assertEquals(listOf(egg, rash), profile.items.value)
            val saved =
                HealthRow(
                    id = "egg",
                    familyId = "family-1",
                    childId = "child-1",
                    kind = "allergy",
                    name = "Egg",
                    note = "Call us",
                    cream = "",
                    creamWhen = "",
                    audience = "everyone",
                    endedOn = null,
                    authorId = "user-me",
                )
            assertEquals(saved, table.stored.value.first())
            val other = table.stored.value.last()
            assertEquals("condition" to "parents", other.kind to other.audience)
            assertEquals("Barrier cream" to "At every change", other.cream to other.creamWhen)
        }

    @Test
    fun `a row without the optional texts reads as empty ones`() =
        profileTest { profile ->
            table.stored.value =
                listOf(HealthRow("h", "family-1", "child-1", "allergy", "Fish", audience = "everyone", authorId = "x"))
            assertEquals(listOf(HealthItem(HealthKind.ALLERGY, "Fish", shared = true, id = "h")), profile.items.value)
        }

    /** One it cannot read must not pass for a current condition, or for one that guests see. */
    @Test
    fun `a row this version cannot read is left out`() =
        profileTest { profile ->
            val fish = HealthRow("h", "family-1", "child-1", "allergy", "Fish", audience = "everyone", authorId = "x")
            table.stored.value =
                listOf(fish.copy(id = "a", kind = "operation"), fish.copy(id = "b", endedOn = "?"), fish)
            assertEquals(listOf("h"), profile.items.value.map { it.id })
        }

    @Test
    fun `an edit writes only what this parent changed`() =
        profileTest { profile ->
            profile.add(rash)
            profile.update(rash.copy(name = "Rash", cream = ""), original = rash)
            assertEquals(listOf("rash" to mapOf("name" to "Rash", "cream" to "")), table.edits)
        }

    @Test
    fun `sharing one condition, and its getting better, are edits of their own`() =
        profileTest { profile ->
            profile.add(rash)
            profile.update(rash.copy(shared = true), original = rash)
            val better = rash.copy(endedOn = LocalDate.of(2026, 12, 25))
            profile.update(better, original = rash)
            profile.update(rash, original = better)
            assertEquals(
                listOf(mapOf("audience" to "everyone"), mapOf("ended_on" to "2026-12-25"), mapOf("ended_on" to null)),
                table.edits.map { it.second },
            )
        }

    @Test
    fun `an edit that changes nothing is not sent`() =
        profileTest { profile ->
            profile.add(egg)
            profile.update(egg.copy(), original = egg)
            assertEquals(emptyList<Any>(), table.edits)
        }

    @Test
    fun `the allergies' switch turns all of them, and no condition`() =
        profileTest { profile ->
            listOf(egg, milk, rash).forEach(profile::add)
            profile.shareAllergies(true)
            assertEquals(listOf("milk" to mapOf("audience" to "everyone")), table.edits)
            profile.shareAllergies(false)
            assertEquals(listOf("egg", "milk"), table.edits.drop(1).map { it.first })
            assertEquals(
                listOf("parents"),
                table.edits
                    .drop(1)
                    .map { it.second["audience"] }
                    .distinct(),
            )
            assertEquals(listOf(false, false, false), profile.items.value.map { it.shared })
        }

    @Test
    fun `a deleted one is gone, and signing out empties the profile`() =
        profileTest { profile ->
            profile.add(egg)
            profile.add(milk)
            profile.delete("egg")
            assertEquals(listOf(milk), profile.items.value)
            context.value = null
            assertEquals(emptyList<HealthItem>(), profile.items.value)
            profile.add(egg)
            assertEquals(1, table.stored.value.size)
        }

    @Test
    fun `another family's profile is not shown`() =
        profileTest { profile ->
            profile.add(egg)
            context.value = Context(familyId = "family-2")
            assertEquals(emptyList<HealthItem>(), profile.items.value)
        }
}
