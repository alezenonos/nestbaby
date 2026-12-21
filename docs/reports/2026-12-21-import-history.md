# Report: Bringing in history from another app

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review; the live database change is not applied) |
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
- `ui/importing/`: the screens, opened from the Family tab by parents. The Timeline no longer regroups
  every entry each second, which matters once there are thousands.
- README, blueprint, design and assessment plan (C5).

## Verification / evidence

To be filled in after the full run.

## Outstanding / next steps

- The live database change, then the new line in the live sync configuration, must be in place before
  this app version is used: without them an import cannot upload, and the undo does not reach the
  other phone. The owner decides when.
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
