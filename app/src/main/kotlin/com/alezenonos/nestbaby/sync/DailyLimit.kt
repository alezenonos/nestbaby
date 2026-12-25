package com.alezenonos.nestbaby.sync

import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * The server's daily limits on a family's new entries (daily entry limit design): [allowed] of them, for those
 * logged and those imported apart. An entry over a limit waits on the phone.
 */
enum class DailyLimit(
    internal val allowed: String,
    internal val syncsAgain: String,
) {
    LOGGED("500 entries", " and will sync by tomorrow"),
    IMPORTED("50,000 imported entries", ", and more will sync from tomorrow"),
    ;

    companion object {
        /** The code the server refuses an entry over a limit with. */
        const val CODE = "PT429"
    }
}

/** What Today says while the server takes no more entries: [title], and [text] with why and what to do. */
data class HeldChanges(
    val title: String,
    val text: String,
)

/** The notice for [waiting] changes behind [limit]; null when there is no limit reached or nothing waits. */
fun heldChanges(
    limit: DailyLimit?,
    waiting: Int,
): HeldChanges? {
    if (limit == null || waiting == 0) return null
    val changes = if (waiting == 1) "1 change is" else "%,d changes are".format(Locale.UK, waiting)
    val they = if (waiting == 1) "It is" else "They are"
    return HeldChanges(
        title = "$changes only on this phone",
        // The phone also takes in nothing new while its own changes wait, so neither side sees the other's.
        text =
            "Your family reached today's limit of ${limit.allowed}. $they safe here${limit.syncsAgain}. " +
                "Until then, this phone and the others don't get each other's changes, " +
                "so tell the others about any medicine you give.",
    )
}

private val ASK_AGAIN_AFTER = Duration.ofMinutes(15)

/**
 * Makes short waits with [wait] until it is worth asking the server for room again: after 15 minutes, or when a
 * new UTC day starts. It goes by the clock [now], because one long wait would stand still while the phone sleeps.
 */
suspend fun untilAskingAgain(
    now: () -> Instant,
    wait: suspend () -> Unit,
) {
    val start = now()
    val day = start.truncatedTo(ChronoUnit.DAYS)
    do {
        wait()
        val time = now()
    } while (time.truncatedTo(ChronoUnit.DAYS) == day && Duration.between(start, time).abs() < ASK_AGAIN_AFTER)
}
