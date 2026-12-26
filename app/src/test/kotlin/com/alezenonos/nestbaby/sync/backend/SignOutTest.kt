package com.alezenonos.nestbaby.sync.backend

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Signing out against a server that cannot be reached, or that fails: the phone signs out all the same. */
class SignOutTest {
    private val signedIn = UserSession(accessToken = "a", refreshToken = "r", expiresIn = 3600, tokenType = "bearer")

    @Test
    fun `without a connection the phone still signs out`() {
        // A port that was free a moment ago: nothing listens there, so every request fails to connect.
        val port = ServerSocket(0).use { it.localPort }
        signsOut(port)
    }

    @Test
    fun `when the server fails the phone still signs out`() {
        ServerSocket(0).use { server ->
            thread(isDaemon = true) {
                server.accept().use { call ->
                    // The whole request head first: closing on unread bytes would look like a lost connection.
                    val head = call.getInputStream().bufferedReader()
                    while (!head.readLine().isNullOrEmpty()) Unit
                    val body = """{"message":"down"}"""
                    val answer =
                        listOf(
                            "HTTP/1.1 500 Internal Server Error",
                            "Content-Type: application/json",
                            "Content-Length: ${body.length}",
                            "Connection: close",
                            "",
                            body,
                        ).joinToString("\r\n")
                    call.getOutputStream().write(answer.toByteArray())
                }
            }
            signsOut(server.localPort)
        }
    }

    private fun signsOut(port: Int) =
        runBlocking {
            val auth = client(port).auth
            // The client starts in the background, and says "signed out" at the end of it.
            auth.awaitInitialization()
            auth.importSession(signedIn, autoRefresh = false)
            assertNotNull(auth.currentSessionOrNull())
            auth.leave()
            assertNull(auth.currentSessionOrNull())
        }

    private fun client(port: Int): SupabaseClient =
        createSupabaseClient("http://127.0.0.1:$port", "key") {
            install(Auth) {
                sessionManager = MemorySessionManager()
                codeVerifierCache = MemoryCodeVerifierCache()
                autoLoadFromStorage = false
                enableLifecycleCallbacks = false
            }
        }
}
