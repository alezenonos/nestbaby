package com.alezenonos.nestbaby.sync

/**
 * A table the phone keeps a copy of. Every column is stored as text; `id` is implicit.
 * [jsonColumns] hold a JSON object as text on the phone and must reach the server as JSON.
 */
data class SyncedTable(
    val name: String,
    val columns: List<String>,
    val jsonColumns: Set<String> = emptySet(),
)

/** The tables the sync service sends to the phone, matching the server's migrations. */
object SyncedTables {
    val all: List<SyncedTable> =
        listOf(
            SyncedTable("family", listOf("created_at")),
            SyncedTable(
                "family_member",
                listOf(
                    "family_id",
                    "user_id",
                    "role",
                    "status",
                    "joined_at",
                    "display_name",
                    "relationship",
                    "left_at",
                ),
            ),
            SyncedTable("child", listOf("family_id", "name", "birth_date", "sex")),
            SyncedTable(
                "entry",
                listOf(
                    "family_id",
                    "child_id",
                    "type",
                    "occurred_at",
                    "ended_at",
                    "time_zone",
                    "details",
                    "author_id",
                    "created_at",
                    "updated_at",
                    "updated_by",
                ),
                jsonColumns = setOf("details"),
            ),
            SyncedTable(
                "memory",
                listOf(
                    "family_id",
                    "child_id",
                    "title",
                    "occurred_on",
                    "note",
                    "author_id",
                    "created_at",
                    "updated_at",
                    "updated_by",
                ),
            ),
        )
}
