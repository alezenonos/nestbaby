package com.alezenonos.nestbaby.sync

/**
 * A table the phone keeps a copy of. Every column is stored as text; `id` is implicit.
 * [jsonColumns] hold JSON as text on the phone and must reach the server as JSON.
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
            SyncedTable(
                "child",
                listOf("family_id", "name", "birth_date", "sex", "festive_off", "easter", "due_date"),
                jsonColumns = setOf("festive_off"),
            ),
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
                    "import_id",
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
                    "import_id",
                    "photo_names",
                    "festive",
                ),
                jsonColumns = setOf("photo_names"),
            ),
            SyncedTable(
                "photo",
                listOf(
                    "family_id",
                    "memory_id",
                    "entry_id",
                    "key_id",
                    "locked_key",
                    "source_name",
                    "author_id",
                    "created_at",
                    "delivered_at",
                ),
            ),
            SyncedTable(
                "health_item",
                listOf(
                    "family_id",
                    "child_id",
                    "kind",
                    "name",
                    "note",
                    "cream",
                    "cream_when",
                    "audience",
                    "ended_on",
                    "author_id",
                    "created_at",
                    "updated_at",
                    "updated_by",
                    "import_id",
                ),
            ),
            SyncedTable(
                "night_plan",
                listOf(
                    "family_id",
                    "first_on",
                    "swap_at",
                    "first_step",
                    "then_step",
                    "handed_to",
                    "handed_at",
                    "ready",
                    "cot",
                    "since",
                    "author_id",
                    "created_at",
                    "updated_at",
                    "updated_by",
                ),
            ),
            SyncedTable(
                "night_rating",
                listOf(
                    "family_id",
                    "child_id",
                    "night",
                    "effort",
                    "author_id",
                    "created_at",
                    "updated_at",
                    "updated_by",
                ),
            ),
            SyncedTable("import_batch", listOf("family_id", "created_by", "created_at", "undone_at")),
        )
}
