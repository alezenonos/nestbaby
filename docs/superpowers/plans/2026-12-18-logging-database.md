# Logging part 2: entries in the phone's database — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Save every logged entry in the phone's synced database and show what the database holds, with names, on each phone's own clock.

**Architecture:** A pure converter maps `Entry` to an `EntryRow` and back. `DatabaseEntryStore` implements the existing `EntryStore` over a small `EntryTable` seam, so its logic is unit tested on the JVM; `PowerSyncEntryTable` implements the seam with SQL on `Backend.database` and is device tested. A new migration adds a server-stamped `updated_by`.

**Tech Stack:** Kotlin, Compose, coroutines/Flow, kotlinx.serialization JSON, PowerSync, Postgres (Supabase), JUnit 5 (unit), JUnit 4 (device).

**Spec:** `docs/superpowers/specs/2026-12-18-logging-database-design.md`

## Global Constraints

- Each phone shows every time on its own clock (decided 2026-12-18).
- Medicine `amount` stored and shown exactly as the form produced it (text). Assurance C3.
- Edits change only `type`, `occurred_at`, `time_zone`, `details`; never family, child or author. Assurance C1.
- Enum values stored as lower-case words (`formula`, `expressed`, `left`, `right`, `wet`, `dirty`, `both`, `dry`, `ml`, `mg`, `drops`, `sachet`, `tablet`).
- The signed-in parent's own entries show "You" (`YOU`); others show `LogContext.nameOf`; unknown ids "Someone".
- Applied migrations are never edited; the new migration is applied live only with Alexandros's OK.
- Concurrent edits to the same entry: later write wins (pending his answer; C4 stays PARTIAL in the report).
- Test first; Kover 80%, PIT 90%; ktlint/detekt/lint clean; expected values come from the design table, not from running the code.
- Commit and push each task to `claude/project-thread-ttnsgw`.

## Review Focus

1. **A row from a newer app version** (unknown `type`, missing field, bad JSON): skipped, never crashes the list. → Task 1 tests `unreadable rows are skipped`.
2. **Time-zone change between logging and viewing** (summer/winter, travel): shown on the viewer's clock. → Task 1 test with `Europe/London` in July (`12:00Z` → 13:00).
3. **Context becomes null** (sign-out) while the store is open: book goes empty, writes are ignored, no crash. → Task 2 test `signing out empties the book`.
4. **Edit of an entry not yet uploaded**: the update keeps the phone-made id and author. → Task 2 test `an edit keeps family child and author`.
5. **Server refusal for another table** (memory): no entry message. → Task 5 test `only entry refusals get a message`.

---

### Task 1: Converter between entries and rows

**Files:**
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/logbook/LogContext.kt`
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/logbook/EntryRows.kt`
- Test: `app/src/test/kotlin/com/alezenonos/nestbaby/logbook/EntryRowsTest.kt`

**Interfaces:**
- Produces:
  - `interface LogContext { val authorId: String; val familyId: String; val childId: String; fun nameOf(userId: String): String }`
  - `data class EntryRow(id: String, familyId: String, childId: String, type: String, occurredAt: String, timeZone: String, details: String, authorId: String, updatedBy: String? = null, createdAt: String? = null, updatedAt: String? = null)`
  - `fun Entry.toRow(context: LogContext, zone: ZoneId): EntryRow` (`occurredAt` ISO-8601 instant with `Z`; `timeZone = zone.id`; `authorId = context.authorId`)
  - `fun EntryRow.toEntry(context: LogContext, zone: ZoneId): Entry?` (null when unreadable)

- [ ] **Step 1: Write the failing tests** — one round-trip test per kind with the design table's JSON, e.g.:

```kotlin
@Test fun `a medicine keeps the dose exactly as typed`() {
    val row = medicine(amount = "2.5", unit = DoseUnit.ML).toRow(ctx, nicosia)
    assertEquals("medicine", row.type)
    assertEquals(Json.parseToJsonElement("""{"name":"Calpol","amount":"2.5","unit":"ml"}"""), Json.parseToJsonElement(row.details))
    assertEquals("2.5 ml", row.toEntry(ctx, nicosia)!!.detail)
}
@Test fun `a time is stored as one moment and shown on the phone's clock`() {
    val row = bottleAt(LocalDateTime.of(2026, 12, 18, 14, 0)).toRow(ctx, nicosia)
    assertEquals("2026-12-18T12:00:00Z", row.occurredAt); assertEquals("Asia/Nicosia", row.timeZone)
    assertEquals(LocalDateTime.of(2026, 12, 18, 12, 0), row.toEntry(ctx, london)!!.at)
}
```
Also: `summer time in London` (`2026-07-01T12:00:00Z` → 13:00 on `Europe/London`); `note is left out when blank`; `own entries show You and others their name`; `changedBy is shown only when updated_at is later than created_at and updated_by is set`; `unreadable rows are skipped` (type `nap`, details `{}` for medicine, details `not json`).

- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests '*EntryRowsTest*'` → FAIL (unresolved references).
- [ ] **Step 3:** Implement with `kotlinx.serialization.json` (`buildJsonObject` / `jsonObject[...]?.jsonPrimitive`); `by = if (authorId == ctx.authorId) YOU else ctx.nameOf(authorId)`; move `YOU` from `ui/Forms.kt` to `LogContext.kt` (keep the `ui` usages compiling via import).
- [ ] **Step 4:** Same command → PASS; `ktlintCheck detektMain detektTest` clean.
- [ ] **Step 5:** Commit "Convert entries to database rows and back"; push.

### Task 2: Database-backed store over a table seam

**Files:**
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/logbook/DatabaseEntryStore.kt`
- Test: `app/src/test/kotlin/com/alezenonos/nestbaby/logbook/DatabaseEntryStoreTest.kt` (with a `FakeEntryTable`)

**Interfaces:**
- Consumes: Task 1.
- Produces:
  - `interface EntryTable { fun rows(familyId: String): Flow<List<EntryRow>>; suspend fun insert(row: EntryRow); suspend fun update(row: EntryRow); suspend fun delete(id: String) }` (`update` writes only type, occurred_at, time_zone, details)
  - `class DatabaseEntryStore(table: EntryTable, context: Flow<LogContext?>, scope: CoroutineScope, zone: () -> ZoneId = ZoneId::systemDefault) : EntryStore`

- [ ] **Step 1: Write the failing tests** (`kotlinx-coroutines-test`, `runTest` + `backgroundScope`): `an added entry appears in the book`; `an edit keeps family child and author` (fake records the row; family/child/author unchanged, `update` called not `insert`); `a delete removes it`; `the book is newest first`; `signing out empties the book` (context → null ⇒ empty book; `add` ⇒ no insert); `entries from the other parent show their name`.
- [ ] **Step 2:** Run `--tests '*DatabaseEntryStoreTest*'` → FAIL.
- [ ] **Step 3:** `book = context.flatMapLatest { c -> c?.let { table.rows(it.familyId).map { rows -> Logbook(rows.mapNotNull { r -> r.toEntry(c, zone()) }) } } ?: flowOf(Logbook.EMPTY) }.stateIn(scope, Eagerly, Logbook.EMPTY)`; writes `scope.launch` with the latest non-null context. Add `Logbook.EMPTY` if absent. `update(entry, by)` ignores `by` (the server stamps the changer).
- [ ] **Step 4:** PASS; add `kotlinx-coroutines-test` to `libs.versions.toml` pinned if not present.
- [ ] **Step 5:** Commit "Keep entries in a database-backed store"; push.

### Task 3: Server stamps who last changed an entry

**Files:**
- Create: `supabase/migrations/20261218210000_entry_updated_by.sql`
- Modify: `supabase/tests/sync_proof_schema.test.sql` (or a new `entry_updated_by.test.sql` that `run.sh` picks up)
- Modify: `app/src/main/kotlin/com/alezenonos/nestbaby/sync/SyncedTables.kt` (add `updated_by` to `entry` and `memory`)

**Interfaces:** Produces column `entry.updated_by uuid` (and `memory.updated_by`), set to `auth.uid()` on every insert and update; null on rows that existed before.

- [ ] **Step 1: Write failing SQL checks:** as user A insert sets `updated_by` = A even when the row sends B; as user B update sets `updated_by` = B and keeps `author_id` = A; existing rows keep `updated_by` null. And run `SyncedTablesTest` after adding the column to `SyncedTables.kt` first → FAIL (server lacks column).
- [ ] **Step 2:** `supabase/tests/run.sh` → FAIL on the new checks.
- [ ] **Step 3:** Migration: `alter table … add column updated_by uuid;` on both tables; `create or replace function public.set_record_times()` = current body plus `new.updated_by := coalesce(auth.uid(), new.updated_by);` on both branches. No backfill.
- [ ] **Step 4:** `supabase/tests/run.sh` and `SyncedTablesTest` PASS.
- [ ] **Step 5:** Commit "Record who last changed an entry"; push. Ask Alexandros before applying it live (layman summary first); note in the report.

### Task 4: PowerSync table and the app's wiring

**Files:**
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/sync/backend/PowerSyncEntryTable.kt`
- Modify: `app/src/main/kotlin/com/alezenonos/nestbaby/ui/NestBabyApp.kt` (take `store: EntryStore? = null`; null ⇒ today's saveable sample store)
- Modify: `app/src/main/kotlin/com/alezenonos/nestbaby/MainActivity.kt` (unchanged behaviour until a `LogContext` source exists: pass null)
- Test: `app/src/androidTest/kotlin/com/alezenonos/nestbaby/sync/e2e/TwoPhoneSyncTest.kt`

**Interfaces:**
- Consumes: Task 2 `EntryTable`, Task 3 column.
- Produces: `class PowerSyncEntryTable(database: PowerSyncDatabase) : EntryTable` (`watch` on `SELECT … FROM entry WHERE family_id = ? ORDER BY occurred_at DESC`).

- [ ] **Step 1: Write failing device tests** in `TwoPhoneSyncTest` using a test `LogContext` built from the joined family: `aMedicineLoggedOnOnePhoneShowsOnTheOtherWithItsDose` (phone A store adds Medicine "2.5" ml; phone B's book shows "2.5 ml", by = A's display name); `anEditShowsLastChangedByOnTheOtherPhone`.
- [ ] **Step 2:** Compile `:app:compileDebugAndroidTestKotlin` → FAIL (unresolved). Device run needs the Task 3 migration live; if not applied, record BLOCKED.
- [ ] **Step 3:** Implement `PowerSyncEntryTable`; `NestBabyApp(store)` parameter; keep `storeSaver` for the sample store only.
- [ ] **Step 4:** Compile passes; existing screenshot tests unchanged (`testDebugScreenshotTestDefaultTestSuite`); CI emulator job runs the e2e test when secrets are present.
- [ ] **Step 5:** Commit "Read and write entries in the phone's database"; push. Tell the accounts thread `NestBabyApp(store)` is ready for its `LogContext`.

### Task 5: Message when a change is refused

**Files:**
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/logbook/Refusals.kt`
- Modify: `app/src/main/kotlin/com/alezenonos/nestbaby/ui/NestBabyApp.kt` (snackbar host; `refusals: Flow<String> = emptyFlow()`)
- Test: `app/src/test/kotlin/com/alezenonos/nestbaby/logbook/RefusalsTest.kt`

**Interfaces:** `const val REFUSED_MESSAGE = "A change couldn't be saved. It has been undone on this phone."`; `fun refusalMessage(change: RejectedChange): String?` (message only when `table == "entry"`).

- [ ] **Step 1:** Tests `an entry refusal gets the message`, `only entry refusals get a message` (table `memory` ⇒ null).
- [ ] **Step 2:** Run → FAIL. **Step 3:** Implement; NestBabyApp collects `refusals` into a `SnackbarHostState`. **Step 4:** PASS; screenshots unchanged.
- [ ] **Step 5:** Commit "Say when a change couldn't be saved"; push.

### Task 6: Part 1 leftovers, report and docs

**Files:**
- Modify: `app/src/main/kotlin/com/alezenonos/nestbaby/logbook/Health.kt` (`[0-9]` instead of `\d`)
- Test: `app/src/test/kotlin/com/alezenonos/nestbaby/logbook/AmountTest.kt` (`"٢.5"` (Arabic-Indic two) → null)
- Test: `app/src/androidTest/kotlin/com/alezenonos/nestbaby/MainActivityTest.kt` (`aHalfFilledMedicineFormSurvivesRotation`: type name and "2,5", rotate via `ActivityScenario.recreate()`, assert both still shown)
- Create: `docs/reports/2026-12-18-logging-database.md` (from `_TEMPLATE.md`; C1, C3 with statuses and evidence classes; C4 PARTIAL "later edit wins, pending owner"; live-migration and device evidence BLOCKED or PASS as found)
- Modify: `README.md`, `CLAUDE.md` description line (entries kept in the phone's database when backend settings and a family exist); `docs/assurance/assessment-plan.md` C3/C4 rows.

- [ ] **Step 1:** Write the AmountTest case and the device test → FAIL / compile.
- [ ] **Step 2:** Fix the pattern → unit PASS.
- [ ] **Step 3:** Run `./gradlew ci` (retry on Maven 429) → BUILD SUCCESSFUL, PIT ≥ 90%.
- [ ] **Step 4:** Run `code-review-skill` over the branch diff; resolve blocking/important findings.
- [ ] **Step 5:** Commit "Report for logging part 2"; push. Open the PR only when Alexandros says so.
