package com.alezenonos.nestbaby.sync.backend

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.exceptions.RestException
import java.io.IOException

/**
 * Signs out, also when the server cannot be reached or fails: the session then goes from this phone only. The
 * server is not told, but the keys to the session are gone, so nobody can use it again from here.
 */
internal suspend fun Auth.leave() {
    try {
        signOut()
    } catch (_: IOException) {
        clearSession()
    } catch (_: RestException) {
        clearSession()
    }
}
