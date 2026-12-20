# Report: Fixes from the first live backup run

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete (awaiting review) |
| Related | PR 64, branch `claude/project-thread-ygtje2`; follows the nightly backup report of 2026-12-20 |

## Task

After the nightly backup was merged, the owner set up the key, storage and secrets and ran the
job by hand. Two runs failed. Goal: make the job work with his key and stop a bad connection
string from showing in the job's log.

## Context

- Run 1 failed at the database step. The password had symbols that were not percent-encoded, and
  the database client's error message quoted part of it. CI hides a secret only when the whole
  value appears, so that part was readable in the log of a public repository for a few minutes.
  The run's logs were deleted and the owner reset the database password.
- Run 2 got past the database and failed at encryption: the owner's key is a post-quantum one
  (`age1pq1...`, made by age 1.3), and the runner's packaged age (1.1) cannot encrypt to it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Post-quantum key | Keep it and update the runner's age; or make a classic key | Keep it, update the job | Stronger for copies kept for 400 days; no redo for the owner | Alexandros (decision card) |
| Where age comes from | Distribution package; official release pinned by checksum | Official v1.3.1 release, SHA-256 pinned | The package is too old; a checksum stops a changed download | Agent |
| Connection errors | Print the client's message; print only the kind of failure | Kind of failure only (bad encoding, wrong password, other) | The message can quote the password | Agent |

## What was done

- `supabase/backup/install-tools.sh`: installs age v1.3.1 from its release, checked against a
  pinned SHA-256, instead of the distribution package.
- `supabase/backup/backup.sh`: when the snapshot connection fails, prints which kind of failure it
  was and never the client's text.
- `supabase/backup/test.sh`: the test key is now post-quantum (`age-keygen -pq`), and a new check
  runs the backup with an unencoded `%` in the password and requires that it fails, says the
  password must be percent-encoded, and never shows the password.
- Runbook and README: age 1.3 or newer, the `-pq` key, and percent-encoding in the connection string.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The old setup fails the new tests | `supabase/backup/test.sh` with age 1.1.1, then age 1.3.1 before the backup.sh change | Fails: no `-pq`; then the leak check fails | Failed both ways | ISOLATED | PASS |
| Backups encrypt to a post-quantum key and decrypt with it | `supabase/backup/test.sh` (age 1.3.1, PG16) | All checks pass | 14 checks passed | INTEGRATED | PASS |
| An unreadable connection string never reaches the output | Same run, new check | Fails, no password in output | Passed | INTEGRATED | PASS |
| The pinned download is the official release | `sha256sum` of `age-v1.3.1-linux-amd64.tar.gz` from the project's GitHub release | Matches the pinned value | Matches | EXTERNAL | PASS |
| Same on Postgres 17 in CI | CI schema tests job on PR 64, commit 458d8e5 (installs age v1.3.1 by checksum) | Pass | Passed | INTEGRATED | PASS |
| A live run uploads an encrypted copy | Nightly backup by hand, after merge | A file under `daily/` | Not run yet | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- After merge: run Nightly backup by hand and check that a file appears under `daily/`.
- `pg_dump` and `pg_restore` errors are still printed as they come; they do not quote the
  connection string, but this was not tested.

## References

- age v1.3.1 release: https://github.com/FiloSottile/age/releases/tag/v1.3.1
- `docs/reports/2026-12-20-nightly-backup.md`, `docs/runbooks/restore-from-backup.md`

## Change log

- 2026-12-20: created.
