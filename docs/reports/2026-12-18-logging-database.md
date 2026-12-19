# Report: Logging part 2, entries in the phone's database

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (built; live migration and device run pending) |
| Related | branch `claude/project-thread-ttnsgw`, design `docs/superpowers/specs/2026-12-18-logging-database-design.md`, plan `docs/superpowers/plans/2026-12-18-logging-database.md` |

## Task

After part 1 (forms and Entry screen, PR 22) and the sync proof (PR 21) merged, Alexandros chose
to design part 2 now ("Start designing now"), approved the design ("Approved") and asked to build
it inline. Goal: every add, edit and delete is kept in the phone's synced database and shown, with
names, on each phone's own clock.

## Context

Part 1 put the screens behind an `EntryStore` interface over an in-memory logbook. The sync proof
added the on-device database (`Backend.database`, local table `entry`) and the uploader that
reports refused changes. Sign-in and family setup on the phone are being built in another thread;
until they land, the app has no family to log into.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Which clock times show in | Viewer's own clock; clock where logged | Each phone's own clock | "Each one should see times in their timezone" | Alexandros |
| How the store reaches the database | Store behind `EntryStore`; mirror in memory; separate DB | Store behind `EntryStore` over an `EntryTable` seam | Screens unchanged; logic unit-testable | Agent (design approved) |
| Own entries' name | "You"; display name | "You" | Keeps today's screens | Agent (agreed by Alexandros) |
| Old rows' `updated_by` | Backfill a guess; leave empty | Leave empty, show no "Last changed by" | Never show a name we don't know | Agent (agreed) |
| Wait for sign-in | Wait; build store now | Build now, wire once sign-in lands | No dependency stall | Agent (agreed) |
| Both parents edit one entry offline | Later edit wins; notify | Later edit wins for now | Matches approved sync rule; rare | Alexandros, 2026-12-19 |
| How the accounts work plugs in | Their `FamilyView`; our interface | Our `LogContext`, they adapt | Neither thread waits | Agreed with accounts thread |
| `NestBabyApp` parameter | `store` + `refusals`; one object | `logging: Logging?` | detekt parameter limit | Agent |
| Final review: dose-only edit on the night clocks go back | Re-derive the moment; keep the stored one | Keep the stored time and zone when the shown time is unchanged | Re-deriving moved such an entry an hour | Agent |
| Final review: write order and failures | One task per change; one queue | One queue, in order; a failed change is skipped and the rest still save; changes waiting at sign-out are dropped | Out-of-order saves could resurrect a deleted entry | Agent |
| Final review: timestamps from the database | ISO only; also a space separator and `+00` | Accept both | Postgres writes the space form; failing would hide every entry | Agent |
| `\d` in `parseAmount` | Change to `[0-9]`; keep | Keep, add test | The test passed unchanged: Kotlin/Java `\d` is ASCII-only by default, so part 1's deferred minor was not a bug | Agent |

## What was done

- `logbook/LogContext.kt`: the interface the accounts work adapts to; `YOU` moved here.
- `logbook/EntryRow.kt`, `logbook/EntryDetails.kt`: entry ⇄ row converter per the design's table;
  UTC moment plus zone; dose as text; unreadable rows skipped.
- `logbook/DatabaseEntryStore.kt`: `EntryTable` seam and the store (book from a watched query of
  the signed-in family's child; writes through one ordered queue, only changed columns on edit,
  nothing while signed out).
- `supabase/migrations/20261218210000_entry_updated_by.sql`: `updated_by` on entry and memory,
  stamped from the signed-in user; `sync/SyncedTables.kt` syncs it.
- `sync/backend/PowerSyncEntryTable.kt`: the seam over the real database.
- `ui/NestBabyApp.kt`: optional `Logging` (store + refusal messages, shown in a snackbar);
  without it the sample draft as before. `logbook/Refusals.kt`: the message.
- Tests: `EntryRowsTest`, `DatabaseEntryStoreTest`, `RefusalsTest`, `AmountTest` (digits),
  schema checks in `supabase/tests/sync_proof_schema.test.sql`, device tests in
  `TwoPhoneSyncTest` and `MainActivityTest`.
- README, CLAUDE.md and the assessment plan's C3/C4 rows updated.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Each kind is saved with the design's details JSON | `EntryRowsTest` | Table in the design | Matches | ISOLATED | PASS |
| A dose reads back exactly as typed (C3) | `EntryRowsTest` medicine | "2.5" ml → "2.5 ml" | "2.5 ml" | ISOLATED | PASS |
| Times show on the reading phone's clock (C3) | `EntryRowsTest` time zone tests | 12:00Z → 14:00 Nicosia, 12:00 London (Dec), 13:00 London (Jul) | Same | ISOLATED | PASS |
| An edit never changes family, child or author (C1) | `DatabaseEntryStoreTest` | Unchanged | Unchanged | ISOLATED | PASS |
| Another family's rows are not shown (C1) | `DatabaseEntryStoreTest` | Not shown | Not shown | ISOLATED | PASS |
| Another child's rows are not shown (C1) | `DatabaseEntryStoreTest` | Not shown | Not shown | ISOLATED | PASS |
| A change waiting at sign-out is not saved (C1) | `DatabaseEntryStoreTest` | Not saved | Not saved | ISOLATED | PASS |
| Changes are saved in the order made | `DatabaseEntryStoreTest` | Add then delete leaves nothing | Nothing | ISOLATED | PASS |
| A failed change does not stop later ones | `DatabaseEntryStoreTest` | Later one saved | Saved | ISOLATED | PASS |
| Dose-only edit keeps the time, even on the night clocks go back (C3) | `DatabaseEntryStoreTest` | London 01:30 GMT on 25 Oct stays 01:30Z | Same | ISOLATED | PASS |
| An edit writes only changed columns (C4) | `DatabaseEntryStoreTest` | Dose edit: no time; time edit: no details | Same | ISOLATED | PASS |
| An edit made while the other parent changed another field keeps their change (C4, PR review) | `DatabaseEntryStoreTest` | Time-only edit sends no details; their dose stays | Same | ISOLATED | PASS |
| A database moment with a space is read | `EntryRowsTest` | `2026-12-18 12:00:00.123+00` → 14:00:00.123 Nicosia | Same | ISOLATED | PASS |
| Server stamps `updated_by`, phone can't fake it | `supabase/tests/run.sh` (local Postgres 16) | Sender recorded; phone value ignored | All checks passed | ISOLATED | PASS |
| Live database has the change | Live catalogue queries 2026-12-19 | Column on entry and memory; trigger stamps it; no anon/authenticated execute | Same | DEPLOYED | PASS |
| Old rows keep `updated_by` empty | Read of the migration | No update statement | None | STATIC | PASS |
| Medicine from phone A shows on B with dose and name | `TwoPhoneSyncTest.aMedicineLogged…` | "2.5 ml", "Parent A" | Not run (no emulator here) | INTEGRATED | NOT_ASSESSED |
| B's edit shows "Last changed by" on A | `TwoPhoneSyncTest.anEditShows…` | "Parent B" | Not run (migration now live; runs in CI sync-e2e) | INTEGRATED | NOT_ASSESSED |
| Half-filled form survives rotation | `MainActivityTest.aHalfFilledMedicineFormSurvivesRotation` | Fields kept | Not run here | INTEGRATED | NOT_ASSESSED |
| Refusal message only for entries | `RefusalsTest` | Message for entry, none for memory | Same | ISOLATED | PASS |
| Two edits to one entry offline (C4) | Design review | Later wins, no notice | Not tested | STATIC | PARTIAL |
| Whole build | `./gradlew ci` | BUILD SUCCESSFUL, PIT ≥ 90% | BUILD SUCCESSFUL, PIT 90% | ISOLATED | PASS |

Each final-review test was also checked by putting its bug back: every one failed.

PIT survivors in the new code are in Kotlin-generated coroutine and inlined standard-library code
(lines past the end of `EntryDetails.kt`; `throwOnFailure` in suspend lambdas).

## Outstanding / next steps

- Applied live 2026-12-19 04:15 UTC (Alexandros ran it in the SQL editor). Checked live: `updated_by`
  (uuid) on entry and memory; `set_record_times` stamps it; anon and authenticated cannot run the
  function. Recorded in `supabase_migrations.schema_migrations` as 20261218210000.
- A notice when one parent's edit replaces the other's (C4 stays PARTIAL; later edit wins for now, decided 2026-12-19).
- The accounts thread wires `Logging(DatabaseEntryStore(...), refusals)` into the app.
- Device tests run in CI's emulator and sync-e2e jobs after the PR is opened.

## References

- Design: `docs/superpowers/specs/2026-12-18-logging-database-design.md`
- Plan: `docs/superpowers/plans/2026-12-18-logging-database.md`
- One-page summaries: https://claude.ai/artifact/5fBfehzbNGT3dg9nfxKTRx,
  https://claude.ai/artifact/EuXHyR1wqE6psisYu7JtKP

## Change log

- 2026-12-18: created.
- 2026-12-19: PR review (Codex): edits are compared with the entry as the edit began, not the latest
  row; the two-phone test's stores take their context before the first write.
- 2026-12-18: final review fixes (child filter, ordered writes, kept time on dose-only edits, changed
  columns only, failed and stale writes, database timestamp format); C1 and C4 rows corrected.
