package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.logbook.FestiveTable
import com.powersync.PowerSyncDatabase
import com.powersync.db.getStringOptional

/** The festive answers on the baby's row in the synced database. */
internal class PowerSyncFestiveTable(
    private val database: PowerSyncDatabase,
) : FestiveTable {
    override suspend fun off(childId: String): String? =
        database
            .getAll("SELECT festive_off FROM child WHERE id = ?", listOf(childId)) {
                it.getStringOptional("festive_off").orEmpty()
            }.firstOrNull()

    override suspend fun saveOff(
        childId: String,
        off: String,
    ) {
        database.execute("UPDATE child SET festive_off = ? WHERE id = ?", listOf(off, childId))
    }

    override suspend fun saveEaster(
        childId: String,
        easter: String?,
    ) {
        database.execute("UPDATE child SET easter = ? WHERE id = ?", listOf(easter, childId))
    }
}
