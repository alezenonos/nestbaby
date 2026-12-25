package com.alezenonos.nestbaby.account

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

private const val NONCE_BYTES = 32
private const val GOOGLE_UNAVAILABLE = "Google sign-in isn't available on this phone."

/** What someone shows to delete their account: that it is theirs. */
sealed interface Proof

/** The account's [password], just typed. */
data class PasswordProof(
    val password: String,
) : Proof

/** How Google's account sheet, which the phone draws, was answered. */
sealed interface GoogleAnswer

/**
 * An account was chosen. [idToken] is Google's signed word for whose it is, and [nonce] the one-time
 * number whose hash is in it, so that a copied token cannot be used again.
 */
data class GoogleSignIn(
    val idToken: String,
    val nonce: String,
) : GoogleAnswer,
    Proof

/** The sheet was closed without choosing. */
data object GoogleClosed : GoogleAnswer

/** The phone has no way to ask: no Google services, or no account that can be used. */
data object GoogleUnavailable : GoogleAnswer

/** Anything else went wrong. */
data object GoogleFailed : GoogleAnswer

/** What is said after [answer]; null when there is nothing to say. */
fun messageFor(answer: GoogleAnswer): String? =
    when (answer) {
        is GoogleSignIn, GoogleClosed -> null
        GoogleUnavailable -> GOOGLE_UNAVAILABLE
        GoogleFailed -> messageFor(AccountResult.FAILED)
    }

/** A one-time number for one Google sign-in. */
fun newNonce(): String = ByteArray(NONCE_BYTES).also(SecureRandom()::nextBytes).hex()

/** The form of [nonce] that Google puts in its token; the server compares the two. */
fun hashedNonce(nonce: String): String = MessageDigest.getInstance("SHA-256").digest(nonce.toByteArray()).hex()

/**
 * Google's number for the account behind [idToken], or null when it cannot be read. Only for comparing on
 * the phone: the server checks the token's signature.
 */
fun googleSubject(idToken: String): String? {
    val claims = idToken.split('.').getOrNull(1) ?: return null
    return try {
        val read = Json.parseToJsonElement(String(Base64.getUrlDecoder().decode(claims)))
        ((read as? JsonObject)?.get("sub") as? JsonPrimitive)?.contentOrNull
    } catch (_: IllegalArgumentException) {
        // Neither base64 nor JSON: the JSON library's own error is one of these too.
        null
    }
}

private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }
