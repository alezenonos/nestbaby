package com.alezenonos.nestbaby.sync

/**
 * What to do when the backend refuses a queued change (sync design, "Writing", step 5).
 */
enum class UploadFailure {
    /** Retrying cannot help: drop the change, let the phone fall back to the server's version, tell the parent. */
    PERMANENT,

    /** No connection, an expired session or a busy server: keep the change queued and retry. */
    TEMPORARY,
    ;

    companion object {
        private const val REFUSED_BY_ACCESS_RULES = "42501"
        private const val DUPLICATE_ROW = "23505"

        // Class 22: data exception. Class 23: a broken rule. 42501: refused by the access rules.
        private val permanent = Regex("""^(22...|23...|42501)$""")

        /** Classifies a database error code; no code at all (a network failure) is temporary. */
        fun of(errorCode: String?): UploadFailure {
            val isPermanent = errorCode != null && permanent.matches(errorCode)
            return if (isPermanent) PERMANENT else TEMPORARY
        }

        /**
         * Whether a new row refused with [errorCode] is worth sending once more as a plain insert.
         * The first try is an insert-or-update, which has to read the row; a member whose
         * membership has ended may no longer read, yet may still send what they logged before it
         * ended (guest accounts design).
         */
        fun worthPlainInsert(errorCode: String?): Boolean = errorCode == REFUSED_BY_ACCESS_RULES

        /** Whether a plain insert refused with [errorCode] found the row there from an earlier try. */
        fun alreadyStored(errorCode: String?): Boolean = errorCode == DUPLICATE_ROW
    }
}
