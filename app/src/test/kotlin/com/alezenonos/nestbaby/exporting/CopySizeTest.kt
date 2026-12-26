package com.alezenonos.nestbaby.exporting

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CopySizeTest {
    @Test
    fun `the size is said in round numbers`() {
        assertEquals("under 1 MB", sizeText(999_999))
        assertEquals("about 1 MB", sizeText(1_000_000))
        assertEquals("about 9 MB", sizeText(9_400_000))
        assertEquals("about 10 MB", sizeText(9_600_000))
        assertEquals("about 190 MB", sizeText(187_000_000))
        assertEquals("about 990 MB", sizeText(994_000_000))
        assertEquals("about 1.0 GB", sizeText(996_000_000))
        assertEquals("about 1.3 GB", sizeText(1_260_000_000))
    }

    @Test
    fun `places on the phone, and Google Drive, are known by their address`() {
        val onPhone =
            listOf(
                "com.android.externalstorage.documents",
                "com.android.providers.downloads.documents",
                "com.android.providers.media.documents",
            )
        onPhone.forEach { assertEquals(SavedAt.THIS_PHONE, savedAt(it), it) }
        assertEquals(SavedAt.DRIVE, savedAt("com.google.android.apps.docs.storage"))
        assertEquals(SavedAt.DRIVE, savedAt("com.google.android.apps.docs.storage.legacy"))
        assertEquals(SavedAt.ELSEWHERE, savedAt("com.example.cloud.documents"))
        assertEquals(SavedAt.ELSEWHERE, savedAt(null))
    }

    @Test
    fun `the reminder says how many, and whether another parent's phone has them`() {
        assertEquals("12 new photos are only on your phones", onlyHereText(12, shared = true))
        assertEquals("1 new photo is only on this phone", onlyHereText(1, shared = false))
        assertEquals("12 photos are not in a copy yet", notCopiedText(12))
        assertEquals("1 photo is not in a copy yet", notCopiedText(1))
    }
}
