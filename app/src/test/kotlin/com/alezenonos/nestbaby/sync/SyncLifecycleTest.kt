package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SyncLifecycleTest {
    private class RecordingEngine : SyncEngine {
        val calls = mutableListOf<String>()

        override suspend fun connect() {
            calls += "connect"
        }

        override suspend fun disconnectAndClear() {
            calls += "clear"
        }
    }

    private fun run(vararg states: AuthState): List<String> {
        val engine = RecordingEngine()
        val auth = MutableStateFlow<AuthState>(AuthState.Unknown)
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { SyncLifecycle(engine).follow(auth) }
            states.forEach { auth.value = it }
            job.cancel()
        }
        return engine.calls
    }

    @Test
    fun `does nothing until the sign-in state is known`() {
        assertEquals(emptyList<String>(), run())
    }

    @Test
    fun `connects when a parent is signed in`() {
        assertEquals(listOf("connect"), run(AuthState.SignedIn("a")))
    }

    @Test
    fun `clears the phone's copy when the parent signs out`() {
        assertEquals(listOf("connect", "clear"), run(AuthState.SignedIn("a"), AuthState.SignedOut))
    }

    @Test
    fun `clears a copy left by an earlier account even when nobody is signed in now`() {
        assertEquals(listOf("clear"), run(AuthState.SignedOut))
    }

    @Test
    fun `does not reconnect when the same parent's session is refreshed`() {
        assertEquals(
            listOf("connect"),
            run(AuthState.SignedIn("a"), AuthState.Unknown, AuthState.SignedIn("a")),
        )
    }

    @Test
    fun `never shows one parent's data to another account on the same phone`() {
        assertEquals(
            listOf("connect", "clear", "connect"),
            run(AuthState.SignedIn("a"), AuthState.SignedIn("b")),
        )
    }
}
