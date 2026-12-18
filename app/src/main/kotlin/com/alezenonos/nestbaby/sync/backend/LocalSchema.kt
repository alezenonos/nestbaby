package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.sync.SyncedTables
import com.powersync.db.schema.Column
import com.powersync.db.schema.Schema
import com.powersync.db.schema.Table

/** The on-device database's tables, one per synced table, every column stored as text. */
val localSchema: Schema =
    Schema(
        SyncedTables.all.map { table ->
            Table(name = table.name, columns = table.columns.map(Column::text))
        },
    )
