package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException

class UploadGroupsTest {
    private fun groups(
        vararg changes: String,
        size: Int = 3,
    ) = uploadGroups(changes.toList(), size) { change -> change.substringBefore(':').takeIf { it.isNotEmpty() } }

    @Test
    fun `new rows of one table go together, in order`() {
        assertEquals(
            listOf(listOf("import:1"), listOf("entry:1", "entry:2"), listOf("memory:1")),
            groups("import:1", "entry:1", "entry:2", "memory:1"),
        )
    }

    @Test
    fun `a group is never larger than the limit`() {
        assertEquals(
            listOf(listOf("entry:1", "entry:2", "entry:3"), listOf("entry:4")),
            groups("entry:1", "entry:2", "entry:3", "entry:4"),
        )
    }

    @Test
    fun `other changes go on their own and in their place`() {
        assertEquals(
            listOf(listOf("entry:1"), listOf(":edit"), listOf(":edit2"), listOf("entry:2")),
            groups("entry:1", ":edit", ":edit2", "entry:2"),
        )
    }

    @Test
    fun `nothing to send is no groups`() {
        assertEquals(emptyList<List<String>>(), groups())
    }

    @Test
    fun `one refused row does not take the others with it`() =
        runTest {
            val stored = mutableListOf<Int>()
            val refused =
                sendDroppingRefused((1..8).toList()) { rows ->
                    if (5 in rows) {
                        "23514"
                    } else {
                        stored += rows
                        null
                    }
                }
            assertEquals(listOf(5 to "23514"), refused)
            assertEquals(listOf(1, 2, 3, 4, 6, 7, 8), stored)
        }

    @Test
    fun `an accepted group is sent once`() =
        runTest {
            var sent = 0
            val refused =
                sendDroppingRefused(listOf(1, 2, 3)) {
                    sent++
                    null
                }
            assertEquals(emptyList<Pair<Int, String>>(), refused)
            assertEquals(1, sent)
        }

    @Test
    fun `a network failure is passed on, so everything is tried again later`() =
        runTest { assertThrows<IOException> { sendDroppingRefused(listOf(1, 2)) { throw IOException("offline") } } }
}
