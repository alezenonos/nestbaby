package com.alezenonos.nestbaby.account

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class UnfinishedAccountTest {
    private val details = AccountDetails("alex@example.com", withGoogle = true, googleName = "Alex Smith")

    @Test
    fun `a new Google account still has to agree and give a name`() {
        assertEquals(UnfinishedAccount("alex@example.com", "Alex Smith", asksName = true), unfinishedAccount(details))
    }

    @Test
    fun `an account that agreed is finished`() {
        assertNull(unfinishedAccount(details.copy(agreedPolicy = "2026-12-25")))
    }

    // Accounts from before the box was asked for go on as they did.
    @Test
    fun `an email account is never asked again`() {
        assertNull(unfinishedAccount(details.copy(withGoogle = false)))
    }

    @Test
    fun `an account that has a name keeps it and only agrees`() {
        assertEquals(
            UnfinishedAccount("alex@example.com", "Al", asksName = false),
            unfinishedAccount(details.copy(displayName = "Al")),
        )
        assertEquals(true, unfinishedAccount(details.copy(displayName = " "))?.asksName)
    }

    @Test
    fun `the name to start from fits, or is empty when Google gave none`() {
        assertEquals("a".repeat(50), unfinishedAccount(details.copy(googleName = "a".repeat(60)))?.name)
        assertEquals("", unfinishedAccount(details.copy(googleName = null))?.name)
    }
}
