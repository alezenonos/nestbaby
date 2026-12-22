package com.alezenonos.nestbaby.family

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// Expected values come from issue 90 and the accounts and family design
// (docs/superpowers/specs/2026-12-18-accounts-and-family-design.md): a display name is 1 to 50
// characters and is changeable by its own parent.
@OptIn(ExperimentalCoroutinesApi::class)
class NameChangeTest {
    private var next = FamilyResult.DONE
    private var hold: CompletableDeferred<Unit>? = null
    private val sent = mutableListOf<String>()

    private val change =
        NameChange(CoroutineScope(UnconfinedTestDispatcher())) { name ->
            sent += name
            val mine = next
            hold?.await()
            mine
        }
    private val state get() = change.state.value

    @Test
    fun `the name is not being edited until the person asks`() {
        assertEquals(NameChangeState(editing = false, message = null, busy = false), state)
    }

    @Test
    fun `asking opens the edit and cancelling closes it without telling the server`() {
        change.edit()
        assertEquals(NameChangeState(editing = true), state)
        change.cancel()
        assertEquals(NameChangeState(), state)
        assertEquals(emptyList<String>(), sent)
    }

    @Test
    fun `saving sends the name without outer spaces and closes the edit`() {
        change.edit()
        change.save("  Mum ")
        assertEquals(listOf("Mum"), sent)
        assertEquals(NameChangeState(), state)
    }

    @Test
    fun `a Greek name is sent as typed`() {
        change.edit()
        change.save("Ελένη")
        assertEquals(listOf("Ελένη"), sent)
    }

    @Test
    fun `a name of 50 characters is sent`() {
        change.edit()
        change.save("x".repeat(50))
        assertEquals(listOf("x".repeat(50)), sent)
    }

    @Test
    fun `a blank or too long name is said without asking the server`() {
        change.edit()
        listOf("", "   ", "x".repeat(51)).forEach { name ->
            change.save(name)
            assertEquals(NameChangeState(editing = true, message = "Enter a name of 1 to 50 characters."), state)
        }
        assertEquals(emptyList<String>(), sent)
    }

    @Test
    fun `offline the edit stays open and says a connection is needed`() {
        next = FamilyResult.OFFLINE
        change.edit()
        change.save("Mum")
        val offline = "You need a connection for this. Check it and try again."
        assertEquals(NameChangeState(editing = true, message = offline), state)
    }

    @Test
    fun `a new try clears the last message and can succeed`() {
        next = FamilyResult.FAILED
        change.edit()
        change.save("Mum")
        assertEquals(NameChangeState(editing = true, message = "Something went wrong. Please try again."), state)
        next = FamilyResult.DONE
        hold = CompletableDeferred()
        change.save("Mum")
        assertEquals(NameChangeState(editing = true, busy = true), state)
        hold?.complete(Unit)
        assertEquals(NameChangeState(), state)
    }

    @Test
    fun `while the server is asked, a second save and a cancel wait`() {
        hold = CompletableDeferred()
        change.edit()
        change.save("Mum")
        change.save("Mama")
        change.cancel()
        assertEquals(listOf("Mum"), sent)
        assertEquals(NameChangeState(editing = true, busy = true), state)
        hold?.complete(Unit)
        assertEquals(NameChangeState(), state)
    }

    @Test
    fun `an answer that arrives after signing out is dropped`() {
        next = FamilyResult.OFFLINE
        hold = CompletableDeferred()
        change.edit()
        change.save("Mum")
        change.forget()
        assertEquals(NameChangeState(), state)
        // The next person on this phone opens their own edit; the last person's answer must not reach it.
        change.edit()
        hold?.complete(Unit)
        assertEquals(NameChangeState(editing = true), state)
    }
}
