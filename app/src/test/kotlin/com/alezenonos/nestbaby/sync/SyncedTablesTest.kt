package com.alezenonos.nestbaby.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Checks the phone's copy of each synced table against the server's migrations, so a column added
 * on one side cannot be forgotten on the other.
 */
class SyncedTablesTest {
    private val migrations: List<String> =
        File("../supabase/migrations")
            .listFiles { file -> file.extension == "sql" }!!
            .sortedBy { it.name }
            .map { it.readText() }

    @Test
    fun `syncs exactly the tables the server publishes`() {
        val sql = migrations.joinToString("\n")
        val created =
            Regex("""create publication powersync for table\s+([^;]+);""", RegexOption.IGNORE_CASE).findAll(sql).last()
        val added = Regex("""alter publication powersync add table public\.(\w+);""").findAll(sql, created.range.last)
        val published =
            created.groupValues[1]
                .split(',')
                .map { it.trim().removePrefix("public.") }
                .toSet() +
                added.map { it.groupValues[1] }
        assertEquals(published, SyncedTables.all.map { it.name }.toSet())
    }

    @Test
    fun `each synced table has the server's columns`() {
        val server = serverColumns()
        SyncedTables.all.forEach { table ->
            assertEquals(server.getValue(table.name), table.columns.toSet(), table.name)
        }
    }

    @Test
    fun `marks exactly the server's json columns`() {
        val sql = migrations.joinToString("\n")
        val server =
            Regex("""create table public\.(\w+) \((.*?)\n\);""", RegexOption.DOT_MATCHES_ALL)
                .findAll(sql)
                .flatMap { table ->
                    Regex("""^\s*(\w+)\s+jsonb\b""", RegexOption.MULTILINE)
                        .findAll(table.groupValues[2])
                        .map { table.groupValues[1] to it.groupValues[1] }
                }.toSet() + addedColumns(sql).filter { it.third == "jsonb" }.map { it.first to it.second }
        val phone = SyncedTables.all.flatMap { table -> table.jsonColumns.map { table.name to it } }.toSet()
        assertEquals(setOf("entry" to "details", "memory" to "photo_names", "child" to "festive_off"), server)
        assertEquals(server, phone)
    }

    /** Column names per table, without `id`, which every synced table has. */
    private fun serverColumns(): Map<String, Set<String>> {
        val columns = mutableMapOf<String, MutableSet<String>>()
        val sql = migrations.joinToString("\n").lines().joinToString("\n") { it.substringBefore("--") }
        Regex("""create table public\.(\w+) \((.*?)\n\);""", RegexOption.DOT_MATCHES_ALL)
            .findAll(sql)
            .forEach { match ->
                columns[match.groupValues[1]] =
                    match.groupValues[2]
                        .lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.startsWith("unique") && !it.startsWith("foreign key") }
                        .filter { Regex("""^\w+\s""").containsMatchIn(it) }
                        .map { it.substringBefore(' ') }
                        .filter { it != "id" }
                        .toMutableSet()
            }
        addedColumns(sql).forEach { (table, column) -> columns.getOrPut(table) { mutableSetOf() } += column }
        return columns
    }

    /** Table, name and type of each column added to a table later; one statement may add several. */
    private fun addedColumns(sql: String): List<Triple<String, String, String>> =
        Regex("""alter table public\.(\w+)([^;]+);""")
            .findAll(sql)
            .flatMap { alter ->
                Regex("""add column (\w+) (\w+)""")
                    .findAll(alter.groupValues[2])
                    .map { Triple(alter.groupValues[1], it.groupValues[1], it.groupValues[2]) }
            }.toList()
}
