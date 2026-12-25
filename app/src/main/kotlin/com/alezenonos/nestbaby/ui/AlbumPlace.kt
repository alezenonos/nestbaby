package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.MemoryStore

/** Where the album is scrolled to in its [grid], and the memory just [added], which it shows next. */
@Stable
internal class AlbumPlace(
    val grid: LazyStaggeredGridState,
) {
    var added by mutableStateOf<String?>(null)

    /** Saves a new [memory] in [store], and has the album show it next. */
    fun add(
        memory: Memory,
        store: MemoryStore,
    ) {
        store.add(memory)
        added = memory.id
    }
}

@Composable
internal fun rememberAlbumPlace(): AlbumPlace {
    val grid = rememberLazyStaggeredGridState()
    return remember(grid) { AlbumPlace(grid) }
}
