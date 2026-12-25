package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.family.FamilyAnswer
import com.alezenonos.nestbaby.family.FamilyResult
import com.alezenonos.nestbaby.family.FamilyService
import com.alezenonos.nestbaby.family.resultForError
import com.alezenonos.nestbaby.family.resultForJoinRefusal
import com.alezenonos.nestbaby.logbook.Sex
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.util.UUID

/** [FamilyService] over the backend's family functions. */
internal class BackendFamily(
    private val client: SupabaseClient,
) : FamilyService {
    override suspend fun createFamily(
        childName: String,
        birthDate: LocalDate,
        sex: Sex?,
    ): FamilyAnswer =
        attempt {
            // The phone chooses the baby's id, as it does for every synced row.
            val childId = UUID.randomUUID().toString()
            val created =
                client.postgrest
                    .rpc(
                        "create_family",
                        buildJsonObject {
                            put("child_id", childId)
                            put("child_name", childName)
                            put("birth_date", birthDate.toString())
                            put("display_name", client.displayName())
                        },
                    ).decodeList<JsonObject>()
                    .single()
            // The family is there whatever this answers: without the sex, the growth screen asks for it.
            sex?.let { attempt { client.saveSex(childId, it) } }
            FamilyAnswer(FamilyResult.DONE, created.text("family_id"))
        }

    override suspend fun createInvitation(
        familyId: String,
        guest: Boolean,
        relationship: String?,
    ): FamilyAnswer =
        attempt {
            val code =
                client.postgrest
                    .rpc(
                        "create_invitation",
                        buildJsonObject {
                            put("target_family", familyId)
                            put("invited_role", if (guest) "guest" else "parent")
                            // Left out when the owner did not say, so the call also fits a
                            // server from before a code could carry it.
                            relationship?.let { put("guest_relationship", it) }
                        },
                    ).decodeAs<String>()
            FamilyAnswer(FamilyResult.DONE, code)
        }

    override suspend fun join(
        code: String,
        relationship: String?,
    ): FamilyResult =
        attempt {
            val answer =
                client.postgrest
                    .rpc(
                        "accept_invitation",
                        buildJsonObject {
                            put("code", code)
                            put("display_name", client.displayName())
                            put("relationship", relationship)
                        },
                    ).decodeList<JsonObject>()
                    .single()
            FamilyAnswer(resultForJoinRefusal(answer.text("refusal")))
        }.result

    override suspend fun inviteStatus(familyId: String): FamilyAnswer =
        attempt {
            val ends =
                client.postgrest
                    .rpc("invitation_status", buildJsonObject { put("target_family", familyId) })
                    .decodeAs<String?>()
            FamilyAnswer(FamilyResult.DONE, ends)
        }

    override suspend fun inviteFor(familyId: String): FamilyAnswer =
        attempt {
            val whom =
                client.postgrest
                    .rpc("invitation_for", buildJsonObject { put("target_family", familyId) })
                    .decodeAs<String?>()
            FamilyAnswer(FamilyResult.DONE, whom)
        }

    override suspend fun cancelInvite(familyId: String): FamilyResult =
        attempt {
            client.postgrest.rpc("cancel_invitation", buildJsonObject { put("target_family", familyId) })
            FamilyAnswer(FamilyResult.DONE)
        }.result

    override suspend fun removeMember(userId: String): FamilyResult =
        attempt {
            client.postgrest.rpc("remove_member", buildJsonObject { put("member_user", userId) })
            FamilyAnswer(FamilyResult.DONE)
        }.result

    override suspend fun leaveFamily(): FamilyResult =
        attempt {
            client.postgrest.rpc("leave_family")
            FamilyAnswer(FamilyResult.DONE)
        }.result

    override suspend fun deleteFamily(): FamilyResult =
        attempt {
            client.postgrest.rpc("delete_family")
            FamilyAnswer(FamilyResult.DONE)
        }.result

    override suspend fun setDisplayName(name: String): FamilyResult =
        attempt {
            client.postgrest.rpc("set_display_name", buildJsonObject { put("display_name", name) })
            FamilyAnswer(FamilyResult.DONE)
        }.result

    private suspend fun attempt(call: suspend () -> FamilyAnswer): FamilyAnswer =
        try {
            call()
        } catch (refused: RestException) {
            FamilyAnswer(resultForError(refused.error))
        } catch (_: HttpRequestException) {
            FamilyAnswer(FamilyResult.OFFLINE)
        } catch (_: HttpRequestTimeoutException) {
            FamilyAnswer(FamilyResult.OFFLINE)
        }
}

private suspend fun SupabaseClient.saveSex(
    childId: String,
    sex: Sex,
): FamilyAnswer {
    postgrest.from("child").update(buildJsonObject { put("sex", sex.key) }) { filter { eq("id", childId) } }
    return FamilyAnswer(FamilyResult.DONE)
}

private fun JsonObject.text(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

/** The name given at sign-up; an account from before names were asked for gets a placeholder. */
private fun SupabaseClient.displayName(): String =
    auth
        .currentUserOrNull()
        ?.userMetadata
        ?.text(DISPLAY_NAME_KEY)
        ?.takeIf { it.isNotBlank() } ?: "Parent"
