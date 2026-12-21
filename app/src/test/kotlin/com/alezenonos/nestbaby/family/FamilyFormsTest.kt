package com.alezenonos.nestbaby.family

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FamilyFormsTest {
    @Test
    fun `a baby's name is trimmed and is 1 to 100 characters`() {
        assertEquals("Mia", cleanBabyName("  Mia "))
        assertEquals("M", cleanBabyName("M"))
        assertEquals("a".repeat(100), cleanBabyName("a".repeat(100)))
        assertNull(cleanBabyName("a".repeat(101)))
        assertNull(cleanBabyName("   "))
        assertNull(cleanBabyName(""))
    }

    @Test
    fun `an invite code ignores letter case and spaces`() {
        assertEquals("ABCDEFGHJK", cleanInviteCode("abcde fghjk"))
        assertEquals("ABCDEFGHJK", cleanInviteCode("  ABCDE  FGHJK "))
        assertEquals("MNPQR23456", cleanInviteCode("MNPQR23456"))
    }

    @Test
    fun `an invite code is exactly 10 characters with no look-alikes`() {
        assertNull(cleanInviteCode("ABCDEFGHJ"))
        assertNull(cleanInviteCode("ABCDEFGHJKM"))
        // 0, O, 1, I and L are never in a code.
        assertNull(cleanInviteCode("ABCDEFGHJ0"))
        assertNull(cleanInviteCode("ABCDEFGHJO"))
        assertNull(cleanInviteCode("ABCDEFGHJ1"))
        assertNull(cleanInviteCode("ABCDEFGHJI"))
        assertNull(cleanInviteCode("ABCDEFGHJL"))
        assertNull(cleanInviteCode("ABCDE-FGHJ"))
        assertNull(cleanInviteCode(""))
    }

    @Test
    fun `a code is shown in two groups of five`() {
        assertEquals("ABCDE FGHJK", groupedCode("ABCDEFGHJK"))
    }

    @Test
    fun `the shared text carries the grouped code and says how long it lasts`() {
        assertEquals(
            "Join our baby's log on NestBaby with this invite code: ABCDE FGHJK. It works once and lasts 72 hours.",
            shareText("ABCDEFGHJK"),
        )
    }

    @Test
    fun `the shared text for a guest says they join as a guest`() {
        assertEquals(
            "Join our baby's log on NestBaby as a guest with this invite code: ABCDE FGHJK. " +
                "It works once and lasts 72 hours.",
            shareText("ABCDEFGHJK", guest = true),
        )
    }
}
