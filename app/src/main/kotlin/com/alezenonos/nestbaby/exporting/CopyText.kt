package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.photos.photosText
import java.util.Locale
import kotlin.math.roundToLong

/** Where a copy was put, as far as the address of the place tells. */
enum class SavedAt { THIS_PHONE, DRIVE, ELSEWHERE }

private val ON_THIS_PHONE =
    setOf(
        "com.android.externalstorage.documents",
        "com.android.providers.downloads.documents",
        "com.android.providers.media.documents",
    )
private const val GOOGLE_DRIVE = "com.google.android.apps.docs."

/** Which place answers to [authority], the app that keeps the file the parent picked. */
fun savedAt(authority: String?): SavedAt =
    when {
        authority in ON_THIS_PHONE -> SavedAt.THIS_PHONE
        authority.orEmpty().startsWith(GOOGLE_DRIVE) -> SavedAt.DRIVE
        else -> SavedAt.ELSEWHERE
    }

/** What a copy made now would hold: its [photos], how many of them are in no copy yet, and about how large. */
data class CopySize(
    val photos: Int = 0,
    val new: Int = 0,
    val bytes: Long = 0,
)

private const val MB = 1_000_000.0
private const val MB_IN_GB = 1_000
private const val TENS = 10

/** [bytes] in round numbers: "about 190 MB". */
fun sizeText(bytes: Long): String {
    val megabytes = (bytes / MB).roundToLong()
    val tens = (bytes / MB / TENS).roundToLong() * TENS
    return when {
        bytes < MB -> "under 1 MB"
        megabytes < TENS -> "about $megabytes MB"
        tens < MB_IN_GB -> "about $tens MB"
        else -> String.format(Locale.ROOT, "about %.1f GB", bytes / MB / MB_IN_GB)
    }
}

/** The reminder's title: [count] photos are only on this phone, or with [shared] on both parents' phones. */
fun onlyHereText(
    count: Int,
    shared: Boolean,
): String {
    val photos = if (count == 1) "1 new photo is" else "$count new photos are"
    return "$photos only on ${if (shared) "your phones" else "this phone"}"
}

/** The line under "Save a copy" while [count] photos are in none. */
fun notCopiedText(count: Int): String = "${photosText(count)} ${if (count == 1) "is" else "are"} not in a copy yet"
