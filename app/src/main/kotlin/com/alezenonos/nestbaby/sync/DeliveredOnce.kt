package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * This flow's values, each handed to one listener only: a value waits until a screen listens, and a
 * screen that starts listening later (after a rotation, say) does not get it again. Gathered in [scope].
 */
fun <T> Flow<T>.deliveredOnce(scope: CoroutineScope): Flow<T> {
    val waiting = Channel<T>(Channel.UNLIMITED)
    scope.launch { collect(waiting::send) }
    return waiting.receiveAsFlow()
}
