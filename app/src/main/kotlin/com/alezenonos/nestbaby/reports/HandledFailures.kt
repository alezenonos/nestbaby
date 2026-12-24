package com.alezenonos.nestbaby.reports

/**
 * Where code that catches a failure and carries on tells of it, so it can become a crash report. Goes
 * nowhere until the app sets [listener], and then only as far as the parent's choice allows.
 */
object HandledFailures {
    @Volatile var listener: ((Throwable) -> Unit)? = null

    fun tell(failure: Throwable) {
        listener?.invoke(failure)
    }
}
