package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.photos.FamilyKey
import com.alezenonos.nestbaby.photos.FileAnswer
import com.alezenonos.nestbaby.photos.PhotoServer
import com.alezenonos.nestbaby.photos.ServerUnreachable
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.ContentType
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.IOException
import java.util.Base64
import java.util.UUID

/** [PhotoServer] over the backend's file store and its key function. */
class BackendPhotos(
    private val client: SupabaseClient,
) : PhotoServer {
    private val bucket get() = client.storage.from("photos")

    override suspend fun keys(familyId: String): List<FamilyKey>? =
        attempt({ null }) {
            client.postgrest
                .rpc("photo_keys", buildJsonObject { put("target_family", familyId) })
                .decodeList<JsonObject>()
                .map { row ->
                    FamilyKey(
                        id = row.getValue("key_id").jsonPrimitive.content,
                        secret = Base64.getDecoder().decode(row.getValue("secret").jsonPrimitive.content),
                        inUse = row.getValue("in_use").jsonPrimitive.boolean,
                    )
                }
        }

    override suspend fun upload(
        path: String,
        bytes: ByteArray,
    ): Boolean =
        attempt({ it == FileAnswer.ALREADY_THERE }) {
            bucket.upload(path, bytes) {
                upsert = false
                contentType = ContentType.Application.OctetStream
            }
            true
        }

    // The delivery network keeps a copy per sign-in and hands it out without asking the access rules, so a photo
    // deleted since would still come back. A new address each time makes it ask.
    override suspend fun download(path: String): ByteArray? =
        attempt({ null }) { bucket.downloadAuthenticated(path) { cacheNonce = UUID.randomUUID().toString() } }

    override suspend fun received(ids: List<String>): Boolean =
        attempt({ false }) {
            client.postgrest.rpc(
                "photo_received",
                buildJsonObject { putJsonArray("photo_ids") { ids.forEach { add(it) } } },
            )
            true
        }

    private suspend fun <T> attempt(
        refused: (FileAnswer) -> T,
        call: suspend () -> T,
    ): T =
        try {
            call()
        } catch (refusal: RestException) {
            val answer = FileAnswer.of(refusal.statusCode, "${refusal.error} ${refusal.description}")
            if (answer == FileAnswer.TRY_LATER) throw ServerUnreachable(refusal)
            refused(answer)
        } catch (failed: HttpRequestException) {
            throw ServerUnreachable(failed)
        } catch (failed: HttpRequestTimeoutException) {
            throw ServerUnreachable(failed)
        } catch (failed: IOException) {
            throw ServerUnreachable(failed)
        }
}
