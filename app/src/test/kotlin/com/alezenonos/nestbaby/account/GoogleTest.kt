package com.alezenonos.nestbaby.account

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Base64

class GoogleTest {
    private fun token(claims: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        return listOf("""{"alg":"RS256"}""", claims, "signature").joinToString(".") {
            encoder.encodeToString(it.toByteArray())
        }
    }

    // FIPS 180-2, appendix B.1: the SHA-256 of "abc".
    @Test
    fun `the nonce sent to Google is the SHA-256 of the one sent to the server, in lower-case hex`() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hashedNonce("abc"))
    }

    @Test
    fun `every sign-in has a nonce of its own, 32 random bytes long`() {
        val nonce = newNonce()
        assertTrue(Regex("[0-9a-f]{64}").matches(nonce), nonce)
        assertNotEquals(nonce, newNonce())
    }

    @Test
    fun `the Google account's number is read from the token`() {
        assertEquals("1234567890", googleSubject(token("""{"sub":"1234567890","name":"Ελενίτσα"}""")))
    }

    @Test
    fun `a token that cannot be read has no account number`() {
        assertNull(googleSubject(""))
        assertNull(googleSubject("no dots"))
        assertNull(googleSubject("a.***.c"))
        assertNull(googleSubject(token("not json")))
        assertNull(googleSubject(token("[]")))
        assertNull(googleSubject(token("""{"name":"Alex"}""")))
        assertNull(googleSubject(token("""{"sub":null}""")))
        assertNull(googleSubject(token("""{"sub":{}}""")))
    }

    @Test
    fun `only an answer with something to say has a message`() {
        assertNull(messageFor(GoogleClosed))
        assertEquals("Google sign-in isn't available on this phone.", messageFor(GoogleUnavailable))
        assertEquals("Something went wrong. Please try again.", messageFor(GoogleFailed))
    }
}
