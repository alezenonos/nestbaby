package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.family.FamilyAnswer
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.FamilyResult
import com.alezenonos.nestbaby.family.FamilyService
import com.alezenonos.nestbaby.family.FamilyStep
import com.alezenonos.nestbaby.family.FoundBaby
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.Sex
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.LocalDate

/** Bringing a baby from another app right after signing up, before there is a family. The file is made up. */
@OptIn(ExperimentalCoroutinesApi::class)
class SetupImportTest {
    private data class Context(
        override val authorId: String = "user-me",
        override val familyId: String = "family-1",
        override val childId: String = "child-1",
    ) : LogContext {
        override fun nameOf(userId: String) = "Someone"
    }

    private object EmptyTable : ImportTable {
        override fun batches(familyId: String): Flow<List<ImportBatch>> = flowOf(emptyList())

        override suspend fun known(familyId: String): Map<String, String?> = emptyMap()

        override suspend fun logged(
            familyId: String,
            childId: String,
        ): List<EntryRow> = emptyList()

        override suspend fun save(changes: ImportChanges) = Unit

        override suspend fun setUndone(
            importId: String,
            undoneAt: String?,
        ) = Unit
    }

    /** Creating a family always works; nothing else is asked for here. */
    private val service =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(FamilyService::class.java)) { _, method, _ ->
            check(method.name == "createFamily") { "${method.name} is not used" }
            FamilyAnswer(FamilyResult.DONE, "family-1")
        } as FamilyService

    private val today = LocalDate.of(2026, 12, 25)
    private val context = MutableStateFlow<LogContext?>(null)

    private inner class Phone(
        scope: CoroutineScope,
    ) {
        val family = FamilyFlow(service, scope) { today }
        val imports = ImportFlow(EmptyTable, context, scope)
        val setup = SetupImport(family, imports)
        val state get() = setup.state.value
        val step get() = family.state.value.step
    }

    private fun setupTest(body: suspend Phone.() -> Unit) {
        runTest(UnconfinedTestDispatcher()) { Phone(backgroundScope).body() }
    }

    private val header =
        "Type,Start Date/time (Epoch),Time Zone,Created By Caregiver,_activityKey,Profile Name," +
            "[Profile] Birth Date,[Profile] Sex,[Vaccine] Vaccine"

    private fun file(vararg lines: String) = readNaraExport((listOf(header) + lines).joinToString("\n"))

    private fun profile(
        born: String,
        sex: String,
    ) = "Profile,1797538380000,Europe/Athens,Sam,p1,Mia,$born,$sex,"

    private val vaccine = "Vaccine,1797538380000,Europe/Athens,Sam,k1,Mia,,,MMR"
    private val mia = file(profile("2026-01-05", "FEMALE"), vaccine)

    @Test
    fun `the file fills in the baby`() =
        setupTest {
            setup.choose { mia }
            assertEquals(FamilyStep.FoundProfile(FoundBaby("Mia", LocalDate.of(2026, 1, 5), Sex.GIRL)), step)
            assertEquals(SetupState(), state)
        }

    @Test
    fun `a boy is found too, and what the file does not say or cannot be is left for the parent`() =
        setupTest {
            setup.choose { file(profile("2026-12-25", "MALE")) }
            assertEquals(FamilyStep.FoundProfile(FoundBaby("Mia", today, Sex.BOY)), step)
            setup.choose { file(profile("2026-12-26", "")) }
            assertEquals(FamilyStep.FoundProfile(FoundBaby("Mia", null, null)), step)
            setup.choose { file("Vaccine,1797538380000,Europe/Athens,Sam,k1,,,,MMR") }
            assertEquals(FamilyStep.FoundProfile(FoundBaby(null, null, null)), step)
        }

    @Test
    fun `the import carries on once the phone has the new family`() =
        setupTest {
            setup.choose { mia }
            family.saveProfile("Mia", LocalDate.of(2026, 1, 5), Sex.GIRL)
            assertEquals(false, state.importing, "the family is not on the phone yet")
            context.value = Context()
            assertEquals(true, state.importing)
            val summary = (imports.state.value.step as ImportStep.Summary).summary
            assertEquals(listOf("Vaccines" to 1), summary.counts)
        }

    @Test
    fun `after the import comes the invite for the other parent`() =
        setupTest {
            setup.choose { mia }
            context.value = Context()
            setup.finish("family-1")
            assertEquals(SetupState(), state)
            assertEquals(FamilyStep.Invite("family-1", code = null, firstTime = true), step)
        }

    @Test
    fun `a file left behind is not brought into a family made or joined later`() =
        setupTest {
            setup.choose { mia }
            setup.forget()
            context.value = Context()
            assertEquals(SetupState(), state)
            assertEquals(ImportStep.Choose, imports.state.value.step)
        }

    @Test
    fun `leaving while the file is read shows nothing afterwards`() =
        setupTest {
            val slow = CompletableDeferred<ImportFile>()
            setup.choose { slow.await() }
            assertEquals(SetupState(reading = true), state)
            setup.forget()
            slow.complete(mia)
            assertEquals(SetupState(), state)
            assertEquals(FamilyStep.Choice, step)
        }

    @Test
    fun `a file that cannot be used says why and stays on the choice`() =
        setupTest {
            setup.choose { readNaraExport("not,an,export\n1,2,3") }
            assertEquals(SetupState(message = NOT_AN_EXPORT), state)
            setup.choose { readImportFile("not text".byteInputStream(), "image/jpeg") }
            assertEquals(SetupState(message = A_PHOTO), state)
            setup.choose { throw IOException("gone") }
            assertEquals(SetupState(message = UNREADABLE), state)
            setup.choose { mia.copy(babies = 2) }
            assertEquals(SetupState(message = SEVERAL_BABIES), state)
            assertEquals(FamilyStep.Choice, step)
            context.value = Context()
            assertEquals(false, state.importing)
        }
}
