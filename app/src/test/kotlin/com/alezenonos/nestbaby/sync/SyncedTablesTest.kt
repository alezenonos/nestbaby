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
        val published =
            Regex("""create publication powersync for table\s+([^;]+);""", RegexOption.IGNORE_CASE)
                .findAll(migrations.joinToString("\n"))
                .last()
                .groupValues[1]
                .split(',')
                .map { it.trim().removePrefix("public.") }
                .toSet()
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
                }.toSet()
        val phone = SyncedTables.all.flatMap { table -> table.jsonColumns.map { table.name to it } }.toSet()
        assertEquals(setOf("entry" to "details"), server)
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
        Regex("""alter table public\.(\w+)\s+add column (\w+)""").findAll(sql).forEach { match ->
            columns.getOrPut(match.groupValues[1]) { mutableSetOf() } += match.groupValues[2]
        }
        return columns
    }
}
