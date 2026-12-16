package com.alezenonos.nestbaby

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GreetingTest {
    @Test
    fun `greets the given name`() {
        assertEquals("Hello, nestbaby!", greeting("nestbaby"))
    }
}
