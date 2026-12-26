package com.alezenonos.nestbaby.photos

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Duration
import java.time.Instant

// Expected values follow the nappy photos design: no photo taken in the app is left lying in it.
class CameraPhotosTest {
    @TempDir lateinit var folder: File

    private val now = Instant.parse("2026-12-26T10:00:00Z")

    private fun taken(
        name: String,
        ago: Duration,
    ) = File(folder, name).apply {
        writeText(name)
        setLastModified(now.minus(ago).toEpochMilli())
    }

    @Test
    fun `a file left behind goes after a day, one the camera may still be filling stays`() {
        taken("old.jpg", Duration.ofHours(25))
        taken("new.jpg", Duration.ofHours(23))
        tidyCamera(folder, now)
        assertEquals(listOf("new.jpg"), folder.list()?.toList())
    }

    @Test
    fun `there is nothing to tidy before the first photo`() {
        val none = File(folder, "none")
        tidyCamera(none, now)
        assertEquals(false, none.exists())
    }
}
