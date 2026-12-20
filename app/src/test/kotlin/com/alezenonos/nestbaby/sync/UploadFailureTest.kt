package com.alezenonos.nestbaby.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UploadFailureTest {
    @Test
    fun `data the server refuses is permanent`() {
        // Class 22: a value of the wrong type or out of range.
        assertEquals(UploadFailure.PERMANENT, UploadFailure.of("22P02"))
        // Class 23: a broken rule, such as an unknown entry type or a child of another family.
        assertEquals(UploadFailure.PERMANENT, UploadFailure.of("23514"))
        assertEquals(UploadFailure.PERMANENT, UploadFailure.of("23503"))
    }

    @Test
    fun `a change the access rules refuse is permanent`() {
        assertEquals(UploadFailure.PERMANENT, UploadFailure.of("42501"))
    }

    @Test
    fun `everything else is temporary and retried`() {
        assertEquals(UploadFailure.TEMPORARY, UploadFailure.of(null))
        assertEquals(UploadFailure.TEMPORARY, UploadFailure.of(""))
        // An unavailable server or a timed-out statement can succeed later.
        assertEquals(UploadFailure.TEMPORARY, UploadFailure.of("57014"))
        assertEquals(UploadFailure.TEMPORARY, UploadFailure.of("PGRST301"))
        // Other members of class 42 are a fault in the app, not in the data; keep them queued.
        assertEquals(UploadFailure.TEMPORARY, UploadFailure.of("42P01"))
        // Codes that only start like a permanent class are not one.
        assertEquals(UploadFailure.TEMPORARY, UploadFailure.of("2250"))
        assertEquals(UploadFailure.TEMPORARY, UploadFailure.of("425010"))
    }

    // Guest accounts design, "what they logged stays": a member whose membership ended may still
    // send a new entry from before it ended, but only as a plain insert.
    @Test
    fun `a new row the access rules refuse is sent once more as a plain insert`() {
        assertTrue(UploadFailure.worthPlainInsert("42501"))
    }

    // The plain insert is itself retried after a lost answer; the row is then already there.
    @Test
    fun `a plain insert refused as a duplicate was already stored`() {
        assertTrue(UploadFailure.alreadyStored("23505"))
        assertFalse(UploadFailure.alreadyStored("23514"))
        assertFalse(UploadFailure.alreadyStored("42501"))
        assertFalse(UploadFailure.alreadyStored(null))
    }

    @Test
    fun `no other failure is sent again as a plain insert`() {
        assertFalse(UploadFailure.worthPlainInsert(null))
        assertFalse(UploadFailure.worthPlainInsert(""))
        assertFalse(UploadFailure.worthPlainInsert("23514"))
        assertFalse(UploadFailure.worthPlainInsert("23505"))
        assertFalse(UploadFailure.worthPlainInsert("PGRST301"))
        assertFalse(UploadFailure.worthPlainInsert("425010"))
    }
}
