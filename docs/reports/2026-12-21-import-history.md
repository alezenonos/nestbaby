# Report: Bringing in history from another app

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Design `2026-12-21-import-design.md`; blueprint step 6; branch `claude/project-thread-7svajj` |

## Task

Alexandros: "Let's implement the ones you can and clarify what i need to do as a last update", then "Yes,
build it and open the PR" to the one-page import design. The goal: a parent picks another baby app's
export file, sees what is in it, brings it in, and can undo that.

## Context

The reader for the file existed since 2026-12-18; nothing saved what it read. Entries and memories
sync through the on-device database, a deleted record never comes back, and guests see entries but no
memories and no other member's name.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the import runs | on the phone through normal sync; on the server | On the phone | The private file stays on the phone and the usual access rules apply | Human (blueprint) |
| Undo | delete the records; hide them under an import record | Hide | Deletes win for good, so a deleted import could never be brought in again | Human (blueprint) |
| Bringing in an undone file | move its records to a new import; bring the old import back | Bring it back | One change to upload instead of thousands | Human, on the one-page design |
| A record that is here already | overwrite; leave; ask | Leave | An import must not undo what a parent changed. A correction made later in the other app is therefore not brought in; the human was told | Agent |
| Who the records are by | the file's names; the importing parent; "Another app" | Stored under the importing parent, shown as "Another app" | The names in the file match no account, and guests must not see them | Agent |
| What the file does not say (amount, length, dose) | leave the row out; guess; say so | Kept, and shown as "not recorded" | The event happened; a guessed dose would be wrong | Agent |
| Bottles that do not say which milk | guess; ask per bottle; ask once | Ask once, only when there are such bottles | Quick for the parent, and nothing is invented | Agent |
| Uploading thousands of rows | one request each; in groups | Groups of up to 500, halved when the server refuses one, so only the bad rows are dropped | A request each would take very long and one bad row would drop everything after it | Agent |

## What was done

- `supabase/migrations/20261221230000_import_batch.sql`: the `import_batch` table with its access rules,
  `import_id` on entries and memories, `photo_names` on memories; the sync configuration sends imports
  to every member.
- `importing/`: `ImportedRows.kt` (the file's rows as entries and memories), `ImportFlow.kt` (choose,
  summary, save, undo), `ImportTable.kt`, `ImportText.kt`.
- `sync/UploadGroups.kt`, `sync/backend/ReportingUploader.kt`, `PowerSyncImportTable.kt`: saving in one
  step and uploading in groups. The entry and memory queries leave out undone imports.
- `logbook/`: records from an import are named "Another app"; what no form shows is kept through edits;
  missing amounts, lengths and doses are said in words.
- Edit forms: a record brought in without an amount, length, dose or food can be saved without one.
- `ui/importing/`: the screens, opened from the Family tab by parents. The Timeline no longer regroups
  every entry each second, which matters once there are thousands.
- README, blueprint, design and assessment plan (C5).

## Verification / evidence

| Claim | Status | Class | Evidence |
|---|---|---|---|
| Rows become the right entries and memories; nothing is brought in twice; undo and bring back work | PASS | ISOLATED | Unit tests, written before the code (made-up rows) |
| Records land only in the signed-in parent's family and baby, whatever ids the file holds (C5) | PASS | ISOLATED | `C5` unit tests |
| Nothing is saved after a sign-out, or from a file about two babies (C5) | PASS | ISOLATED | `C5` unit tests |
| The database lets only a family's parents write imports, and ties records to an import of the same family (C5) | PASS | INTEGRATED | `supabase/tests/run.sh` on a local Postgres |
| Style, code smells, Android Lint, line coverage of at least 80% | PASS | STATIC, ISOLATED | `scripts/local-ci.sh` |
| Tests catch at least 90% of small code changes | PASS | ISOLATED | PIT test strength 92%, before the last merge of `main` |
| The screens look as designed | PASS | ISOLATED | Screenshot tests, looked at |
| The backup still restores every table | PASS | INTEGRATED | `supabase/backup/test.sh` |
| An import reaches the other phone, its undo hides it there, and bringing it back shows it again (C5) | PASS | DEPLOYED | `TwoPhoneSyncTest` against the live services, CI run 50902711750. The run before the sync configuration was deployed failed at the undo, as it should |
| The real export file comes in as expected | NOT_ASSESSED | EXTERNAL | The file was not available here |

The code review found six things. Five are fixed with a test or screenshot: saving after a sign-out,
files about two babies, solids without a food, editing a record without an amount, and an empty
closing message. The sixth, both parents bringing in the same file before syncing, is a known limit in
the design.

## Outstanding / next steps

- The live database change was applied and the live sync configuration deployed on 2026-12-21, both with
  the owner's approval, before this change is merged.
- Growth and sleep rows are counted as left out. Choosing the same file again once the import covers
  them adds just those.
- The real export file was not available here. The mapping was checked with made-up rows only; the
  reader was checked against the real file on 2026-12-18.
- Whether the other app keeps its row identifiers from one export to the next has not been checked.
  The summary shows how many records are already here before anything is saved.
- The time and battery a 5,000-record import takes on a real phone have not been measured.
- Photos (step 7) and "Save a copy" (step 6b) are separate.

## References

- `docs/superpowers/specs/2026-12-21-import-design.md`, `docs/superpowers/specs/2026-12-18-app-blueprint.md`

## Change log

- 2026-12-21: created.
- 2026-12-22: merged `main` (growth, curves, deleting an empty family). Growth rows still stay out of an
  import, so the summary now says "not brought in yet". No change to how imports work.
