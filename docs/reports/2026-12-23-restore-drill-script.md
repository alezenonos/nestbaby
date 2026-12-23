# Report: restore drill script

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete; the drill itself is not run yet |
| Related | Branch `claude/project-thread-ht173e`; runbook `docs/runbooks/restore-from-backup.md`; release gate trial run 51177031025 |

## Task

The trial release run showed C6 (restore after losing the backend) has never been proven: backups
run nightly but no copy has been restored. Alexandros chose to run the restore drill on his Mac and
asked for the steps when it is the right time.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the drill runs | Owner's computer; a workflow holding the private key | Owner's computer | The private key never leaves his hands | Owner |
| How | Runbook commands typed one by one; one script | One script, `supabase/backup/drill.sh` | Fewer chances to mistype on the night; tested on every change by `test.sh` | Agent |
| What it checks | Counts only; counts and photo keys; also photo files | Every table's count against that night's log line, plus the photo keys | The log line is the backup's own record of the source; photo files are copied separately and need the photo store's keys | Agent |

## What was done

- `supabase/backup/drill.sh`: builds a throwaway database from the migrations, decrypts and loads the
  copy as the runbook's recovery does, compares each table's count with `SOURCE_ROWS`, restores the
  photo keys, prints `DRILL PASSED` or names the tables that differ, and deletes the database and the
  decrypted copy on exit.
- `supabase/backup/test.sh`: runs the drill on the backup it makes (passes, keys restored), with one
  count changed (fails, names the table), and checks no database is left and no family data shows.
- Code review fixes: a real copy's accounts tables have more columns and tables than the local
  stand-in, so the drill creates them from the copy first (a test now backs up such a database and
  drills it; it failed before the fix); the counts must match both ways and an empty or cut-short
  line fails; the photo keys restored must equal the run log's count.
- Runbook: the drill section names the script and the command.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The new checks failed before the script existed | `supabase/backup/test.sh` | Fails at the drill check | `FAILED: a drill on a good copy passes` (no such file) | ISOLATED | PASS |
| Drill passes on a good copy, also one with the hosted accounts schema; fails on a count that differs, a cut-short or garbled line, or missing photo keys; leaves nothing | `supabase/backup/test.sh` on Postgres 16, age 1.3.1 | All checks pass | `All backup checks passed.` | ISOLATED | PASS |
| A real copy restores (C6) | The drill on his Mac | `DRILL PASSED` | Not run yet | - | NOT_ASSESSED |

## Outstanding / next steps

1. The owner runs the drill once the photo store settings are in and a nightly backup with photos has
   succeeded, then the result goes into a report and C6's row in the assessment plan.
2. Photo files are not part of the drill; restoring them is runbook step 4.6.
