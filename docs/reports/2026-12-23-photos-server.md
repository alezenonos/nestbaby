# Report: photos on memories, the server part

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete (live since 2026-12-23) |
| Related | PR 99, branch `claude/project-thread-xn3qn6` |

## Task

Alexandros: "In the meantime can we progress the app in terms of anything pending before publishing a
first version?" This part is step 7 of the blueprint, photos on memories. Goal: design it, then build the
server's part.

## Context

Memories were text only. Imported memories keep the names of their photos. The scope asks for photos
encrypted before upload; how the family's key is made, shared, recovered and withheld was open.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Who keeps the family's key | the server; only the phones, with a recovery code | the server | A new phone opens every photo after sign-in, and nothing can be lost with a phone. The cost: whoever runs the server could open them, so the app must not claim otherwise | Human (2026-12-22) |
| Build the design, server first | build; change it first | build | | Human (2026-12-22) |
| A key per photo, locked with the family's key | one family key for all files | a key per photo | Changing who holds the key later means locking the small keys again, not uploading every photo again | Agent |
| Where the key is kept | an ordinary table; the database's vault | the vault | A copy of the database alone does not open the photos | Agent |
| When a file is accepted | anywhere in the family's folder; only when its photo's record exists | with its record | One rule covers other families, guests, removed parents and deleted photos | Agent |
| Who deletes files | phones; a nightly job | the nightly job (part 2) | One place covers a deleted photo, memory, family or account, and a stolen session cannot wipe the files | Agent |
| When a parent goes | keep the key; retire it | retire it | The person has seen the key; later photos should not open with it | Agent |
| Limit of 5 photos per memory | server; app | app | A server limit would refuse a photo when both parents add at once | Agent |

## What was done

- `supabase/migrations/20261223100000_photos.sql`: tables `photo` and `photo_key`, the function
  `photo_keys()`, triggers that retire and forget keys, a private `photos` bucket and its two access rules.
- `powersync/sync-config.yaml`: parents' phones get the photo records.
- `supabase/tests/`: `photos.test.sql`, `photo_keys.test.sql` (two sessions at once, and a restore), stand-ins for the vault and the file store, and the new table in
  the publication check.
- `SyncedTables.kt`: the new table's columns, because a unit test holds that list to the server's.
- The design, the plan, and the blueprint, README and assessment plan rows.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The tests fail without the change | `photos.test.sql` without the migration | fails | `relation "public.photo_key" does not exist` | INTEGRATED | PASS |
| Only a family's active parents get its photo records, keys and files | `supabase/tests/run.sh` | every check passes | every check passes, with the sync parity check | INTEGRATED | PASS |
| The tests notice a weakened rule | 21 changes to the migration, one at a time | each fails a check | each failed one | INTEGRATED | PASS |
| Two phones asking for the first key at once get the same one | six connections at once, by hand | one key | one key | INTEGRATED | PASS |
| A parent being removed never ends up holding the key in use | `photo_keys.test.sql`, two sessions racing | no key, or a retired one | failed before the fix below; passes now | INTEGRATED | PASS |
| The backup still works with the new tables | `supabase/backup/test.sh` | passes | passes | INTEGRATED | PASS |
| The phone's table list matches the server's | `SyncedTablesTest` | fails before the list is changed, passes after | failed on the unlisted `photo`; passes with it | ISOLATED | PASS |
| The app's own checks pass | `scripts/local-ci.sh`: style, lint, unit, coverage, mutation, screenshot, build | all pass | all pass; the emulator and two-phone tests did not run here | ISOLATED | PASS |
| The hosted vault encrypts the keys | none; the provider's documentation says so | encrypted at rest | not checked by us | EXTERNAL | NOT_ASSESSED |
| The rules hold on the real file store | none; the tests use a stand-in table | same answers | not live yet | DEPLOYED | NOT_ASSESSED |
| The live database has the merged change | read-only queries on the live project after the human partner ran it | the same functions, rules, grants, constraints and private bucket as the repository | the same (function texts compared by checksum, ignoring spaces) | DEPLOYED | PASS |

The tests above ran on Postgres 16. The hosted database is version 17, which the pull request's own checks use.

## Review

The review before the pull request found three faults, each reproduced by a test and then fixed:

- A parent whose removal finished while their phone waited for the key could still get the next one.
- A key made at the moment a parent was removed stayed in use.
- After a restore without the vault, a family would have had no key and no way to get a new one.

## Outstanding / next steps

- **The sync filter** still has to be deployed by the human partner; the migration is live.
- **Part 2 comes before any photo is stored.** Today's backup would hold the photo records but neither the
  files nor keys that open in another project, and nothing removes files without a record.
- Then the app, the saved-photo folder, and the privacy policy pages.
- Nothing on the server limits how many photos a parent stores; one file is at most 3 MB.
- Account deletion removes the last parent's photo records and keys (tested together); the files wait for the
  nightly job.

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`, plan
  `docs/superpowers/plans/2026-12-23-photos-server.md`.

## Change log

- 2026-12-23: created.
