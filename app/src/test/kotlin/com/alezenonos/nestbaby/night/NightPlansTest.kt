package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.LogContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** The plan and the answers kept in the phone's database. */
@OptIn(ExperimentalCoroutinesApi::class)
class NightPlansTest {
    private data class Context(
        override val authorId: String = "alex",
        override val familyId: String = "family-1",
        override val childId: String = "child-1",
    ) : LogContext {
        override fun nameOf(userId: String) = "Someone"
    }

    /** Stands in for the phone's tables, recording each change. */
    private class FakeTable : NightTable {
        val plans = MutableStateFlow(emptyMap<String, NightPlanRow>())
        val ratings = MutableStateFlow(emptyList<NightRatingRow>())
        val changes = mutableListOf<Map<String, String?>>()

        override fun plan(childId: String): Flow<NightPlanRow?> = plans.map { it[childId] }

        override suspend fun insertPlan(row: NightPlanRow) {
            plans.value += row.childId to row
        }

        override suspend fun updatePlan(
            childId: String,
            changes: Map<String, String?>,
        ) {
            this.changes += changes
        }

        override suspend fun deletePlan(childId: String) {
            plans.value -= childId
        }

        override fun ratings(childId: String): Flow<List<NightRatingRow>> {
            val all = ratings
            return all.map { rows -> rows.filter { it.childId == childId } }
        }

        override suspend fun saveRating(row: NightRatingRow) {
            ratings.value = ratings.value.filterNot { it.id == row.id } + row
        }
    }

    private val table = FakeTable()
    private val context = MutableStateFlow<LogContext?>(Context())
    private val athens = ZoneId.of("Europe/Athens")
    private val plan = NightPlan("alex", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE)
    private val row =
        NightPlanRow(
            childId = "child-1",
            familyId = "family-1",
            firstOn = "alex",
            swapAt = "03:00",
            firstStep = "hand",
            thenStep = "cuddle",
            handedTo = null,
            handedAt = null,
            authorId = "alex",
            ready = null,
            cot = "beside",
            since = null,
        )

    private fun plansTest(body: suspend CoroutineScope.(NightPlans) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            backgroundScope.body(NightPlans(table, context, backgroundScope) { athens })
        }

    @Test
    fun `a new plan is saved for the baby and shown`() =
        plansTest { plans ->
            assertNull(plans.plan.value)
            plans.save(plan)
            assertEquals(row, table.plans.value["child-1"])
            assertEquals(plan, plans.plan.value)
        }

    @Test
    fun `a change writes only what differs, and leaves a swap alone`() =
        plansTest { plans ->
            table.plans.value = mapOf("child-1" to row.copy(handedTo = "sam", handedAt = "2026-12-24T23:10:00Z"))
            plans.save(plan.copy(swapAt = null, thenStep = Soothe.MILK))
            assertEquals(listOf(mapOf("swap_at" to null, "then_step" to "milk")), table.changes)
            plans.save(plan)
            assertEquals(1, table.changes.size)
        }

    @Test
    fun `the ready-made plan, where the cot is and since when are kept too`() =
        plansTest { plans ->
            val back = plan.using(ReadyPlan.BACK).copy(cot = Cot.OWN_ROOM, since = LocalDate.of(2026, 12, 25))
            plans.save(back)
            assertEquals(row.copy(ready = "back", cot = "own_room", since = "2026-12-25"), table.plans.value["child-1"])
            assertEquals(back, plans.plan.value)
            plans.save(back.copy(ready = null, cot = Cot.BESIDE, since = null))
            assertEquals(listOf(mapOf("ready" to null, "cot" to "beside", "since" to null)), table.changes)
        }

    @Test
    fun `a swap says who took over and when, as a moment both phones agree on`() =
        plansTest { plans ->
            plans.save(plan)
            plans.handTo("sam", LocalDateTime.of(2026, 12, 25, 1, 10))
            assertEquals(listOf(mapOf("handed_to" to "sam", "handed_at" to "2026-12-24T23:10:00Z")), table.changes)
        }

    @Test
    fun `what the server sends back reads the same`() =
        plansTest { plans ->
            table.plans.value =
                mapOf(
                    "child-1" to row.copy(swapAt = "03:00:00", handedTo = "sam", handedAt = "2026-12-24 23:10:00Z"),
                )
            val at = LocalDateTime.of(2026, 12, 25, 1, 10)
            assertEquals(plan.copy(handedTo = "sam", handedAt = at), plans.plan.value)
        }

    /** A plan from a later version must not send a parent the wrong way at night. */
    @Test
    fun `a plan this version cannot read is not shown`() =
        plansTest { plans ->
            listOf(
                row.copy(firstStep = "dance"),
                row.copy(thenStep = "dance"),
                row.copy(swapAt = "?"),
                row.copy(swapAt = "15:00"),
                row.copy(ready = "dance"),
                row.copy(cot = "?"),
                row.copy(since = "?"),
            ).forEach {
                table.plans.value = mapOf("child-1" to it)
                assertNull(plans.plan.value, it.toString())
            }
        }

    @Test
    fun `stopping removes it, and signing out hides it`() =
        plansTest { plans ->
            plans.save(plan)
            plans.stop()
            assertNull(plans.plan.value)
            plans.save(plan)
            context.value = null
            assertNull(plans.plan.value)
        }

    @Test
    fun `an answer is kept by its night, and a second one replaces it`() =
        plansTest { plans ->
            val night = LocalDate.of(2026, 12, 24)
            plans.rate(night, Effort.HARD)
            plans.rate(night, Effort.SOME)
            plans.rate(night.minusDays(1), Effort.EASY)
            val first = table.ratings.value.first()
            val expected =
                NightRatingRow(ratingId("child-1", night), "family-1", "child-1", "2026-12-24", "some", "alex")
            assertEquals(expected, first)
            assertEquals(mapOf(night to Effort.SOME, night.minusDays(1) to Effort.EASY), plans.ratings.value)
        }

    @Test
    fun `an answer this version cannot read is left out`() =
        plansTest { plans ->
            val fine = NightRatingRow("a", "family-1", "child-1", "2026-12-24", "easy", "alex")
            table.ratings.value = listOf(fine, fine.copy(id = "b", night = "?"), fine.copy(id = "c", effort = "awful"))
            assertEquals(mapOf(LocalDate.of(2026, 12, 24) to Effort.EASY), plans.ratings.value)
        }

    private fun family(vararg parents: String) =
        FamilyView(
            userId = "alex",
            familyId = "family-1",
            childId = "child-1",
            childName = "Mia",
            birthDate = LocalDate.of(2026, 10, 16),
            isOwner = true,
            members =
                parents.map { FamilyMember(it, it, "parent", null) } + FamilyMember("maria", "Maria", "guest", null),
        )

    /** A moment without turns would ring, at night, every reminder they hold back. */
    @Test
    fun `the turns are told only once the phone's database has answered`() =
        runTest(UnconfinedTestDispatcher()) {
            val told = mutableListOf<OffTurns?>()
            val families = MutableSharedFlow<LogContext?>()
            backgroundScope.launch { offTurns(table, families) { athens }.collect(told::add) }
            // As the app starts: not known yet who is signed in.
            families.emit(null)
            assertEquals(emptyList<OffTurns?>(), told)
            table.plans.value = mapOf("child-1" to row)
            families.emit(family("alex", "sam"))
            val off = OffTurns(OffTime(LocalTime.of(3, 0), LocalTime.of(7, 0)))
            assertEquals(listOf<OffTurns?>(off), told)
            families.emit(family("alex"))
            table.plans.value = emptyMap()
            assertEquals(listOf(off, OffTurns(null), null), told.distinct())
        }
}
