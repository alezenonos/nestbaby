package com.alezenonos.nestbaby.logbook

import com.alezenonos.nestbaby.photos.PHOTO_LIMIT
import com.alezenonos.nestbaby.sync.RejectedChange

/** What the app says when the server refuses a change the parents see and the phone undoes it. */
const val REFUSED_MESSAGE = "A change couldn't be saved. It has been undone on this phone."

/** The message to show for [change], or null when it is about something else. */
fun refusalMessage(change: RejectedChange): String? =
    when {
        change.table == "photo" && change.errorCode == BROKEN_RULE -> ONE_PHOTO_TOO_MANY
        change.table in SHOWN_TABLES -> REFUSED_MESSAGE
        else -> null
    }

// Of a photo the server checks one rule: how many its memory has. Both parents can add at once.
private const val BROKEN_RULE = "23514"
private const val ONE_PHOTO_TOO_MANY =
    "A photo wasn't added: its memory already has $PHOTO_LIMIT. The picture is still where you picked it from."

private val SHOWN_TABLES =
    setOf("entry", "memory", "import_batch", "child", "photo", "health_item", "night_plan", "night_rating")
