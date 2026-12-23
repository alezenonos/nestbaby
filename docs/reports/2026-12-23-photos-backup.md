# Report: photos on memories, the backup

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and the photo store's access key) |
| Related | PR 100, branch `claude/project-thread-xn3qn6`, PR 99 (server part) |

## Task

Part 2 of the approved photo design: the nightly backup must hold the photo files and keys that open them,
and the files of deleted photos must go. This comes before any photo is stored.

## Context

The nightly backup held the photo records only. The files are in the file store, and the vault encrypts the
keys in a way only the same project can undo. Deleting a record, a family or an account leaves its files.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Who removes files, and when | in the design | the nightly job; from the backup after 40 days | Matches the privacy policy's 40 days | Human (design, 2026-12-22) |
| How the keys are kept | in the dump; a file next to it | a file next to it, for the same private key | The dump of the vault does not open elsewhere, and a plain table would put keys in the database | Agent |
| Encrypt the files again | yes; no | no | The phones encrypted them; the keys are in the backup only encrypted for the owner | Agent |
| Order of the steps | clean first; copy first | copy first | A file leaves the store only once the backup has it, so a mistake can be undone for 40 days | Agent |
| What proves a delete | a missing record; a note the delete left | the note: a new table `deleted_photo`, filled however the photo went. The existing `deleted_record` loses its notes when a family goes | A database that lost its rows looks the same as one whose photos were deleted. Costs one more live change | Agent |
| Before the access key exists | fail; skip | skip while there are no photos, fail from the first photo on | Tonight's backup keeps working, and a photo is never silently without a copy | Agent |

## What was done

- `supabase/migrations/20261223120000_deleted_photo.sql`: a deleted photo leaves its random id and the time.
- `supabase/backup/photos.sh`: copies new files, clears out those of deleted photos, reports lost files.
- `supabase/backup/backup.sh`: also writes `nestbaby-<time>.photo-keys.age`, from the dump's own snapshot.
- `supabase/backup/restore-photo-keys.sh`: puts the keys into a new project's vault.
- `photos.test.sh` with `fake_s3.py` (a stand-in store that refuses early deletes, as the real one's lock
  does), more checks in `test.sh`, both run by CI and `scripts/local-ci.sh`.
- The nightly workflow, the restore runbook, README, the design, the blueprint and the assessment plan (C6).

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Every photo file gets an identical copy, once | `photos.test.sh` | same bytes, not sent again | as expected | INTEGRATED | PASS |
| A deleted photo leaves the store that night and the backup after 40 days | same, with files aged 39 and 41 days | there at 39, gone at 41 | as expected | INTEGRATED | PASS |
| A database that lost its photo rows leads to no delete | same, with the table emptied | the run fails, no file changes | as expected | INTEGRATED | PASS |
| Nothing is deleted without the database or a store | same | the run fails, no file changes | as expected | INTEGRATED | PASS |
| After a recovery a parent gets the same photo key | `test.sh` | the same key | the same | INTEGRATED | PASS |
| The keys never show in the backup files or the output | `test.sh` searches both | not found | not found | INTEGRATED | PASS |
| The tests notice a broken script | 14 changes to `photos.sh`, one at a time | each fails a check | each failed one | INTEGRATED | PASS |
| The job works on the real file store and backup bucket | needs the access key | copies and deletes | not run | DEPLOYED | BLOCKED |
| A copy opens with the key from the backup | needs the app part's file format | the photo | not run | DEPLOYED | NOT_ASSESSED |

## Review

The review before the pull request found seven points; all are fixed or written down:

- The first version took a missing record as a delete, so an emptied table would have cleared every photo.
- A backup without the photo keys passed as good. Now a photo without its key fails the run.
- A photo deleted, restored and deleted again could lose its copy early. The delete's own date now counts.
- Copies ran one at a time and could outlast the job. They run eight at a time, and a timeout is reported.
- The runbook did not switch the nightly job off during a recovery, and did not cover the photos of a
  single restored family.
- The runbook said the lock stops a leaked key from erasing copies. That holds for the last 30 days only.
  **Accepted risk to confirm:** someone with all repository secrets could erase older photo copies.

The automated review on the pull request found two more, both fixed:

- With no photo records and no notes at all, the lost-rows check stayed silent. The test now empties both.
- A family deleted after a photo restarted that photo's 40 days. Notes are now kept per photo.

## Outstanding / next steps

- **The live change** `20261223120000_deleted_photo.sql` needs the human partner's yes after merge.
- The human partner makes the photo store's access key, adds the four `PHOTOS_S3_` secrets, and checks that
  the bucket's 40-day rules cover only `daily/` and `monthly/`. Then a run by hand.
- The app part: add, see and remove photos, and the check that a copy opens.
- The privacy policy says the nightly job handles the data for a few minutes; it now handles the photo keys
  too. The policy part of the photo design covers the wording.

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`, runbook
  `docs/runbooks/restore-from-backup.md`.

## Change log

- 2026-12-23: created.
