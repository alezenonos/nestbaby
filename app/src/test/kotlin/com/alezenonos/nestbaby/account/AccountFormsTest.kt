package com.alezenonos.nestbaby.account

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AccountFormsTest {
    @Test
    fun `a name is trimmed and must be 1 to 50 characters`() {
        assertEquals("Alex", cleanName("  Alex "))
        assertEquals("A", cleanName("A"))
        assertEquals("a".repeat(50), cleanName("a".repeat(50)))
        assertNull(cleanName("a".repeat(51)))
        assertNull(cleanName("   "))
        assertNull(cleanName(""))
    }

    @Test
    fun `an email is trimmed and lower-cased`() {
        assertEquals("alex@example.com", cleanEmail("  Alex@Example.COM "))
    }

    @Test
    fun `an email needs one at sign with a dotted domain after it`() {
        assertEquals("a@b.co", cleanEmail("a@b.co"))
        assertNull(cleanEmail("alex"))
        assertNull(cleanEmail("alex@example"))
        assertNull(cleanEmail("@example.com"))
        assertNull(cleanEmail("alex@@example.com"))
        assertNull(cleanEmail("alex@exa mple.com"))
        assertNull(cleanEmail("alex@.com"))
        assertNull(cleanEmail("alex@example."))
        assertNull(cleanEmail(""))
    }

    @Test
    fun `a password needs at least 8 characters`() {
        assertTrue(validPassword("12345678"))
        assertTrue(validPassword("a much longer password"))
        assertFalse(validPassword("1234567"))
        assertFalse(validPassword(""))
    }

    @Test
    fun `a code is exactly 6 digits and spaces are ignored`() {
        assertEquals("123456", cleanCode("123456"))
        assertEquals("123456", cleanCode(" 123 456 "))
        assertEquals("012345", cleanCode("012345"))
        assertNull(cleanCode("12345"))
        assertNull(cleanCode("1234567"))
        assertNull(cleanCode("12345a"))
        // The characters just before 0 and just after 9.
        assertNull(cleanCode("12345/"))
        assertNull(cleanCode("12345:"))
        assertNull(cleanCode(""))
    }
}
