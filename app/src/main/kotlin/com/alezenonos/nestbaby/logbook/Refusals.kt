package com.alezenonos.nestbaby.logbook

import com.alezenonos.nestbaby.sync.RejectedChange

/** What the app says when the server refuses a change to an entry or a memory and the phone undoes it. */
const val REFUSED_MESSAGE = "A change couldn't be saved. It has been undone on this phone."

/** The message to show for [change], or null when it is not an entry's or a memory's. */
fun refusalMessage(change: RejectedChange): String? = REFUSED_MESSAGE.takeIf { change.table in SHOWN_TABLES }

private val SHOWN_TABLES = setOf("entry", "memory")
