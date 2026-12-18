package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** A change the backend refused for good, so the phone dropped it. */
data class RejectedChange(
    val table: String,
    val id: String,
    val errorCode: String,
)

/**
 * Tells the screens about changes the backend refused, so the app can say a change could not be
 * saved. The most recent rejections wait for a listener, so one reported while no screen is open
 * is not lost.
 */
class RejectedChanges {
    private val flow =
        MutableSharedFlow<RejectedChange>(
            replay = REPLAYED,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    val events: SharedFlow<RejectedChange> = flow.asSharedFlow()

    fun report(change: RejectedChange) {
        flow.tryEmit(change)
    }

    private companion object {
        const val REPLAYED = 16
    }
}
