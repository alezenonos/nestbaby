package com.alezenonos.nestbaby.ui.printing

import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.time.Duration.Companion.minutes

/** Design (2026-12-25-print-memories-design.md): what happens between Print and the phone's print screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class MemoryPrinterTest {
    private val smile = Memory("First smile", LocalDate.of(2026, 12, 9), YOU, id = "smile")
    private val ready = CompletableDeferred<ReadyToPrint>()
    private var opened = 0

    private fun TestScope.printer() = MemoryPrinter(backgroundScope, { ready.await() }) { opened++ }

    private fun without(count: Int) = ReadyToPrint(listOf(PrintedMemory(smile, emptyList())), count)

    @Test
    fun `it opens the print screen once the photos are there`() =
        runTest {
            val printer = printer()
            printer.print(listOf(smile))
            runCurrent()
            assertTrue(printer.fetching)
            assertEquals(0, opened)

            ready.complete(without(0))
            runCurrent()
            assertFalse(printer.fetching)
            assertEquals(1, opened)
        }

    @Test
    fun `a double tap opens one print screen, and a later tap another`() =
        runTest {
            val printer = printer()
            ready.complete(without(0))
            printer.print(listOf(smile))
            runCurrent()
            printer.print(listOf(smile))
            runCurrent()
            assertEquals(1, opened)

            advanceTimeBy(1.minutes)
            printer.print(listOf(smile))
            runCurrent()
            assertEquals(2, opened)
        }

    @Test
    fun `it asks before printing without photos`() =
        runTest {
            val printer = printer()
            ready.complete(without(2))
            printer.print(listOf(smile))
            runCurrent()
            assertEquals(2, printer.asking?.without)
            assertEquals(0, opened)

            printer.answer(print = false)
            assertNull(printer.asking)
            assertEquals(0, opened)

            printer.print(listOf(smile))
            runCurrent()
            printer.answer(print = true)
            assertEquals(1, opened)
        }

    @Test
    fun `cancelling prints nothing, and Print works again`() =
        runTest {
            val printer = printer()
            printer.print(listOf(smile))
            runCurrent()
            printer.cancel()
            runCurrent()
            assertFalse(printer.fetching)

            ready.complete(without(0))
            runCurrent()
            assertEquals(0, opened)
            printer.print(listOf(smile))
            runCurrent()
            assertEquals(1, opened)
        }
}
