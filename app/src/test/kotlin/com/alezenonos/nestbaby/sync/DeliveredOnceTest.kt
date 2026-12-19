package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeliveredOnceTest {
    @Test
    fun `a message waits for a screen and is shown once, not again to the next screen`() =
        runTest(UnconfinedTestDispatcher()) {
            val source = MutableSharedFlow<String>(replay = 16)
            source.emit("refused")
            val once = source.deliveredOnce(backgroundScope)

            val first = mutableListOf<String>()
            val firstScreen = launch { once.collect { first += it } }
            firstScreen.cancel()
            val second = mutableListOf<String>()
            val secondScreen = launch { once.collect { second += it } }
            source.emit("refused again")
            secondScreen.cancel()

            assertEquals(listOf("refused"), first)
            assertEquals(listOf("refused again"), second)
        }
}
