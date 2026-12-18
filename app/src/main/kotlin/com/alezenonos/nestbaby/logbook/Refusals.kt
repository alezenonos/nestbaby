package com.alezenonos.nestbaby.logbook

import com.alezenonos.nestbaby.sync.RejectedChange

/** What the app says when the server refuses an entry change and the phone undoes it. */
const val REFUSED_MESSAGE = "A change couldn't be saved. It has been undone on this phone."

/** The message to show for [change], or null when it is not an entry's. */
fun refusalMessage(change: RejectedChange): String? = REFUSED_MESSAGE.takeIf { change.table == "entry" }
