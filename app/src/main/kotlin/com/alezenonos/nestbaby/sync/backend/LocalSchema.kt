package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.sync.SyncedTables
import com.powersync.db.schema.Column
import com.powersync.db.schema.Schema
import com.powersync.db.schema.Table
import com.powersync.db.schema.TrackPreviousValuesOptions

/** The column of an entry that holds several things two parents can change. */
internal const val DETAILS = "details"

/**
 * The on-device database's tables, one per synced table, every column stored as text. A changed JSON column is
 * queued with what it held before, so the upload can tell which of its fields this phone changed.
 */
val localSchema: Schema =
    Schema(
        SyncedTables.all.map { table ->
            Table(
                name = table.name,
                columns = table.columns.map(Column::text),
                trackPreviousValues =
                    TrackPreviousValuesOptions(columnFilter = listOf(DETAILS), onlyWhenChanged = true)
                        .takeIf { DETAILS in table.jsonColumns },
            )
        },
    )
