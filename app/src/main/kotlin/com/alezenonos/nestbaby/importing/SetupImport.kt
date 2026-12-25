package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.FamilyStep
import com.alezenonos.nestbaby.family.FoundBaby
import com.alezenonos.nestbaby.logbook.Sex
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Whether the file is being read, why it could not be used ([message]), and whether its records are now
 * [importing] into the new family.
 */
data class SetupState(
    val reading: Boolean = false,
    val message: String? = null,
    val importing: Boolean = false,
)

/**
 * Starts a family from another app's file: the file fills in the baby's profile on [family]'s screens, and
 * once this phone has the family that makes, [imports] carries on with the same file. The file is kept only
 * in memory, so closing the app in between leaves the parent to choose it again from the Family tab.
 */
class SetupImport(
    private val family: FamilyFlow,
    private val imports: ImportFlow,
) {
    private val states = MutableStateFlow(SetupState())
    val state: StateFlow<SetupState> = states.asStateFlow()

    private var job: Job? = null

    /** Reads the file [open] gives, shows the baby in it, and brings it in once there is a family. */
    fun choose(open: suspend () -> ImportFile) {
        forget()
        states.value = SetupState(reading = true)
        job =
            imports.scope.launch {
                val file =
                    readOneBaby(
                        open,
                        refused = {
                            states.value = SetupState(message = it)
                            null
                        },
                    ) { it } ?: return@launch
                states.value = SetupState()
                family.show(FamilyStep.FoundProfile(file.foundBaby(family.today())))
                imports.current.filterNotNull().first()
                imports.read { file }
                states.value = SetupState(importing = true)
            }
    }

    /** The parent is done with the import into [familyId]: next is the invite for the other parent. */
    fun finish(familyId: String) {
        forget()
        family.show(FamilyStep.Invite(familyId, code = null, firstTime = true))
    }

    /** Lets go of the file: when the parent takes another way in, or signs out. */
    fun forget() {
        job?.cancel()
        states.value = SetupState()
    }
}

/** The baby in the file. A birth date after [today] cannot be right, so the parent picks it instead. */
private fun ImportFile.foundBaby(today: LocalDate): FoundBaby {
    val born = child?.birthDate?.takeUnless { it.isAfter(today) }
    return FoundBaby(baby, born, sexOf(child?.sex))
}

private fun sexOf(written: String?): Sex? =
    when (written) {
        "FEMALE" -> Sex.GIRL
        "MALE" -> Sex.BOY
        else -> null
    }
