package com.alezenonos.nestbaby.photos

/** What a refusal by the file store means for the phone. */
enum class FileAnswer {
    /** The same file was stored by an earlier try whose answer was lost. */
    ALREADY_THERE,
    TRY_LATER,
    NO,
    ;

    companion object {
        private const val UNAUTHORISED = 401
        private const val TIMED_OUT = 408
        private const val CONFLICT = 409
        private const val TOO_MANY = 429
        private const val SERVER_ERROR = 500

        /** Reads the HTTP [status] and the [reason] sent with it; the store sends a duplicate as 400 or as 409. */
        fun of(
            status: Int,
            reason: String,
        ): FileAnswer =
            when {
                status == CONFLICT || "Duplicate" in reason -> ALREADY_THERE
                status >= SERVER_ERROR || status in setOf(UNAUTHORISED, TIMED_OUT, TOO_MANY) -> TRY_LATER
                else -> NO
            }
    }
}
